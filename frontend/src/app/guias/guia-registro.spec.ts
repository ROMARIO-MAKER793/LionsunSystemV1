import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Rol, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { clientesCsrfInterceptor } from '../clientes/clientes-csrf.interceptor';
import { guiasCsrfInterceptor } from './guias-csrf.interceptor';
import { GuiasService } from './guias.service';
import { RegistroDeGuia } from './guia-registro';
import { RegistroGuia, importeCanonico, jsonRegistroGuia } from './registro-guia.model';
import { fechaLima } from '../inicio/periodo';

const cliente = { id: 50, nombre: 'PRUEBA UX043A simulada', documento: null, activo: true };
const datos = (): RegistroGuia => ({ clienteId: 50, numeroGuia: '000029', fechaEntrega: fechaLima(), cantidadDocenas: 1, importeTotal: '1.50', observaciones: 'PRUEBA UX043A' });
const guia = () => ({ id: 120, ...datos(), vendedorId: 1, importeInicial: 1.5, saldoInicial: 1.5, importeVigente: 1.5, saldoPendiente: 1.5, origen: 'NUEVA', version: 0, estado: 'VIGENTE', operacionAnulacionId: null, fechaAnulacion: null });
const pagina = <T>(content: T[]) => ({ content, page: 0, size: 20, hasNext: false });
describe('Registro de guías: contrato, CSRF y recuperación idempotente', () => {
  let mock: HttpTestingController;
  let cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'prueba', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes),
      provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor, clientesCsrfInterceptor, guiasCsrfInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre,
        limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({ 'X-XSRF-TOKEN': 'token-anterior-fixture' }) } },
    ] }); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { try { mock.verify(); } finally { vi.restoreAllMocks(); } });
  const req = (url: string, method = 'GET') => mock.expectOne(r => r.url === url && r.method === method);
  const abrir = () => RouterTestingHarness.create('/app/guias/nueva');
  const instancia = (h: RouterTestingHarness): RegistroDeGuia => h.fixture.debugElement.query(By.directive(RegistroDeGuia)).componentInstance;
  const csrf = (token = 'token-nuevo-fixture') => req('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token });
  const rechazar = (r: ReturnType<typeof req>, status = 400, cuerpo: object = {}) => r.flush(cuerpo, { status, statusText: 'Error' });
  it('ADMINISTRADOR carga apertura de cliente inactivo con corte, CSRF e importes exactos', async () => {
    const h = await abrir(); const f = instancia(h);
    f.cambiarModo(true);
    req('/api/admin/guias/apertura-historica').flush({ id: 1, fechaCorte: '2026-11-01', estado: 'EN_CARGA' });
    f.seleccionar({ ...cliente, activo: false });
    f.form.patchValue({ numeroGuia: '000029', fechaEntrega: '2023-10-15', importeTotal: '600.01' });
    f.apertura.patchValue({ referencia: 'fila-29', motivo: 'Cartera conciliada', importeOriginal: '1000.02', pagoPrevio: '400.01' });
    h.detectChanges();
    expect(h.routeNativeElement?.textContent).toContain('2026-11-01');
    f.guardar(); mock.expectNone(r => r.method === 'POST');
    f.apertura.controls.confirmar.setValue(true); f.guardar(); csrf();
    const r = req('/api/admin/guias/apertura-historica', 'POST');
    expect(r.request.body).toContain('"importeOriginal":1000.02,"pagoPrevio":400.01,"saldoApertura":600.01');
    expect(JSON.parse(r.request.body)).toMatchObject({ loteId: 1, clienteId: 50, cantidadDocenas: null, numeroGuia: '000029' });
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('token-nuevo-fixture');
    const clave = r.request.headers.get('Idempotency-Key');
    r.error(new ProgressEvent('error')); f.guardar(true); csrf();
    const mismo = req('/api/admin/guias/apertura-historica', 'POST');
    expect(mismo.request.headers.get('Idempotency-Key')).toBe(clave);
    expect(mismo.request.body).toBe(r.request.body); rechazar(mismo);
  });
  it('VENDEDOR conserva el alta normal y no solicita el lote administrativo', async () => {
    usuario.update(u => u ? { ...u, rol: 'VENDEDOR' } : null);
    const h = await abrir(); const f = instancia(h); h.detectChanges();
    expect(h.routeNativeElement?.querySelector('#registro-historica')).toBeNull();
    f.cambiarModo(true); expect(f.historica()).toBe(false);
    mock.expectNone('/api/admin/guias/apertura-historica');
  });
  function completar(f: RegistroDeGuia) { f.seleccionar(cliente); f.form.patchValue({ ...datos(), cantidadDocenas: '1', observaciones: datos().observaciones ?? '' }); }
  async function detalle(h: RouterTestingHarness) {
    await h.fixture.whenStable(); req('/api/guias/120').flush(guia()); req('/api/clientes/50').flush(cliente);
    req('/api/clientes/50/credito').flush({ clienteId: 50, creditoDisponibleTotal: 0 }); req('/api/clientes/50/cobranzas').flush(pagina([]));
    if (usuario()?.rol !== 'VENDEDOR') req('/api/admin/clientes/50/movimientos-guias').flush({ clienteId: 50, filtros: { guiaId: 120 }, zonaNegocio: 'America/Lima', movimientos: { contenido: [], page: 0, size: 20, hasNext: false, totalElementos: 0, totalPaginas: 0 }, consultadoEn: '2026-11-26T00:00:00Z' });
    h.detectChanges();
  }
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR'])('%s registra con POST 201, número textual, CSRF nuevo y sin vendedorId', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); mock.expectNone(r => r.method === 'POST'); csrf(); const r = req('/api/guias', 'POST');
    const cuerpo = JSON.parse(r.request.body); expect(cuerpo).toEqual({ ...datos(), importeTotal: 1.5 }); expect(cuerpo.numeroGuia).toBe('000029'); expect(cuerpo.vendedorId).toBeUndefined(); expect(typeof cuerpo.cantidadDocenas).toBe('number');
    expect(r.request.headers.get('Content-Type')).toBe('application/json'); expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('token-nuevo-fixture'); expect(r.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/); expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false);
    expect(TestBed.inject(Router).url).toBe('/app/guias/nueva'); r.flush({ version: 1, operacionId: 90, guia: guia() }, { status: 201, statusText: 'Created' }); await detalle(h);
    expect(TestBed.inject(Router).url).toBe('/app/guias/120'); expect(h.routeNativeElement?.textContent).toContain('Guía registrada correctamente');
    expect(TestBed.inject(GuiasService).recuperar().numero).toBe('000029'); mock.expectNone(r => r.url.startsWith('/api/admin/reportes'));
  });
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'])('Nueva guía solo aparece según permiso de %s', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await RouterTestingHarness.create('/app/guias'); h.detectChanges();
    expect(!!h.routeNativeElement?.querySelector('a[href="/app/guias/nueva"]')).toBe(rol !== 'LECTOR'); mock.expectNone('/api/guias');
  });
  it('LECTOR no abre formulario ni escribe por servicio directo', async () => {
    usuario.update(u => u ? { ...u, rol: 'LECTOR' } : null); const h = await abrir(); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('permanece en consulta'); expect(h.routeNativeElement?.querySelector('form')).toBeNull();
    let status = 0; TestBed.inject(GuiasService).registrar(datos(), 'clave-fixture').subscribe({ error: e => status = e.status }); expect(status).toBe(403); mock.expectNone('/api/auth/csrf');
  });
  it.each(['', '12345', '1234567', '12A456', '1e0001'])('valida número físico %j sin convertirlo ni enviar', async numeroGuia => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.numeroGuia.setValue(numeroGuia); f.guardar(); expect(f.form.controls.numeroGuia.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('texto de búsqueda no sustituye a un cliente seleccionado', async () => {
    const h = await abrir(); const f = instancia(h); f.form.patchValue({ ...datos(), cantidadDocenas: '1', observaciones: datos().observaciones ?? '' }); f.busqueda.setValue('Cliente sin seleccionar'); f.guardar(); expect(f.error()).toContain('Selecciona'); mock.expectNone('/api/auth/csrf');
  });
  it('busca clientes reales, excluye selección inactiva y cancela búsquedas antiguas', async () => {
    const h = await abrir(); const f = instancia(h); f.busqueda.setValue(' PRUEBA '); f.buscarClientes(); const viejo = req('/api/clientes'); f.busqueda.setValue('otro'); f.buscarClientes(); expect(viejo.cancelled).toBe(true);
    const r = req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('otro'); r.flush([{ ...cliente, activo: false }, { ...cliente, id: 51 }]);
    f.seleccionar({ ...cliente, activo: false }); expect(f.cliente()).toBeNull(); f.seleccionar({ ...cliente, id: 51 }); expect(f.cliente()?.id).toBe(51);
  });
  it('enviar el formulario de búsqueda solicita clientes sin recargar ni escribir', async () => {
    const h = await abrir(); h.detectChanges();
    const input = h.routeNativeElement!.querySelector<HTMLInputElement>('#registro-cliente')!;
    input.value = 'PRUEBA'; input.dispatchEvent(new Event('input'));
    const evento = new Event('submit', { bubbles: true, cancelable: true });
    h.routeNativeElement!.querySelector('form.busqueda')!.dispatchEvent(evento);
    expect(evento.defaultPrevented).toBe(true);
    const r = req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('PRUEBA'); r.flush([cliente]);
    h.detectChanges(); expect(h.routeNativeElement!.querySelectorAll('.clientes button').length).toBe(1);
    mock.expectNone(r => r.method !== 'GET');
  });
  it.each(['', '2999-01-01', '2026-02-30'])('rechaza fecha vacía, futura o inexistente %j', async fechaEntrega => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.fechaEntrega.setValue(fechaEntrega); f.guardar(); expect(f.form.controls.fechaEntrega.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('obtiene hoy en Lima aunque UTC ya cambió de día', () => {
    expect(fechaLima(new Date('2026-11-26T02:00:00Z'))).toBe('2026-11-25');
  });
  it.each(['', '0', '-1', '1.5', '2147483648'])('docenas requiere entero positivo válido: %j', async cantidadDocenas => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.cantidadDocenas.setValue(cantidadDocenas); f.guardar(); expect(f.form.controls.cantidadDocenas.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it.each(['0', '0.00', '-1', '1.001', '100000000000000000', '1e3', '1,50'])('importe inválido %s no se envía', async importe => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.importeTotal.setValue(importe); f.guardar(); expect(f.form.controls.importeTotal.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('serializa todo el rango BigDecimal sin pasar por Number ni perder centavos', async () => {
    expect(importeCanonico('0001.5')).toBe('1.50'); expect(importeCanonico('99999999999999999.99')).toBe('99999999999999999.99');
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.importeTotal.setValue('99999999999999999.99'); f.guardar(); csrf(); const r = req('/api/guias', 'POST');
    expect(r.request.body).toContain('"importeTotal":99999999999999999.99}'); expect(r.request.body).not.toContain('"importeTotal":"'); rechazar(r);
  });
  it('escapa observaciones y omite campos de negocio no admitidos en el formulario', () => {
    const texto = jsonRegistroGuia({ ...datos(), observaciones: 'Prueba "Ñ"\nsegunda línea' }); expect(JSON.parse(texto).observaciones).toBe('Prueba "Ñ"\nsegunda línea');
    expect(JSON.parse(texto).saldoPendiente).toBeUndefined(); expect(JSON.parse(texto).origen).toBeUndefined();
  });
  it('observaciones admite como máximo 1000 caracteres', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.observaciones.setValue('x'.repeat(1001)); f.guardar(); expect(f.form.controls.observaciones.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('doble envío y salir mientras se guarda no duplican POST ni CSRF', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); f.guardar(); csrf(); const r = req('/api/guias', 'POST'); f.guardar(); expect(f.puedeSalir()).toBe(false); f.cancelar(); expect(TestBed.inject(Router).url).toBe('/app/guias/nueva'); mock.expectNone('/api/auth/csrf'); rechazar(r);
  });
  it.each([400, 403, 404, 409, 500, 0])('maneja HTTP %s sin éxito, pérdida de datos ni reintento automático', async status => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf(); const r = req('/api/guias', 'POST');
    if (status === 0) r.error(new ProgressEvent('error')); else rechazar(r, status, { mensaje: 'no-mostrar-dato-privado' });
    h.detectChanges(); expect(f.form.controls.numeroGuia.value).toBe('000029'); expect(f.error()).not.toBe(''); expect(h.routeNativeElement?.textContent).not.toContain('no-mostrar-dato-privado'); expect(TestBed.inject(Router).url).toBe('/app/guias/nueva'); mock.expectNone('/api/auth/csrf');
  });
  it('409 no se interpreta siempre como duplicado y permite corregir solo expresamente', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf(); const r = req('/api/guias', 'POST'); rechazar(r, 409); expect(f.error()).toContain('cliente inactivo'); expect(f.bloqueado()).toBe(true);
    f.comprobarNumero(); rechazar(req('/api/guias'), 404); expect(f.consultaNumero()).toContain('No se encontró'); mock.expectNone('/api/auth/csrf');
    const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false); f.corregirFormulario(); expect(f.bloqueado()).toBe(true); confirmar.mockReturnValue(true); f.corregirFormulario(); expect(f.bloqueado()).toBe(false);
    f.form.controls.numeroGuia.setValue('000030'); f.guardar(); csrf(); const nuevo = req('/api/guias', 'POST'); expect(nuevo.request.headers.get('Idempotency-Key')).not.toBe(r.request.headers.get('Idempotency-Key')); rechazar(nuevo);
  });
  it('consulta número ocupado por GET sin adoptarlo, redirigir ni crear automáticamente', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.comprobarNumero(); const r = req('/api/guias'); expect(r.request.params.get('numero')).toBe('000029'); r.flush(guia());
    expect(f.consultaNumero()).toContain('no demuestra'); expect(TestBed.inject(Router).url).toBe('/app/guias/nueva'); mock.expectNone(r => r.method !== 'GET');
    f.form.controls.numeroGuia.setValue('abc'); f.comprobarNumero(); expect(f.encontrada()).toBeNull();
  });
  it('timeout permite consultar y reintentar con idéntica clave/cuerpo, incluso si cambian controles', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf(); const r = req('/api/guias', 'POST'); r.error(new ProgressEvent('timeout'));
    f.form.patchValue({ numeroGuia: '111111', importeTotal: '999.99' }); f.comprobarNumero(); const lectura = req('/api/guias'); expect(lectura.request.params.get('numero')).toBe('000029'); lectura.flush(guia());
    expect(TestBed.inject(Router).url).toBe('/app/guias/nueva'); f.guardar(true); csrf('token-reintento'); const replay = req('/api/guias', 'POST');
    expect(replay.request.body).toBe(r.request.body); expect(replay.request.headers.get('Idempotency-Key')).toBe(r.request.headers.get('Idempotency-Key')); expect(replay.request.headers.get('X-XSRF-TOKEN')).toBe('token-reintento');
    replay.flush({ version: 1, operacionId: 90, guia: guia() }, { status: 201, statusText: 'Created' }); await detalle(h);
  });
  it('un número no encontrado después del timeout no provoca un POST automático', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf(); req('/api/guias', 'POST').error(new ProgressEvent('timeout')); f.comprobarNumero(); rechazar(req('/api/guias'), 404);
    expect(f.consultaNumero()).toContain('No garantiza'); expect(f.reintentable()).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('CSRF_INVALIDO solo permite reintento expreso, con token renovado y clave original', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf('t1'); const r = req('/api/guias', 'POST'); rechazar(r, 403, { codigo: 'CSRF_INVALIDO' }); f.guardar(); mock.expectNone('/api/auth/csrf');
    f.guardar(true); csrf('t2'); const replay = req('/api/guias', 'POST'); expect(replay.request.headers.get('X-XSRF-TOKEN')).toBe('t2'); expect(replay.request.headers.get('Idempotency-Key')).toBe(r.request.headers.get('Idempotency-Key')); expect(replay.request.body).toBe(r.request.body); rechazar(replay);
  });
  it('respuesta CSRF inválida impide POST', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); req('/api/auth/csrf').flush({ headerName: 'Incorrecto', token: 'fixture' }); mock.expectNone(r => r.method === 'POST'); expect(f.error()).not.toBe('');
  });
  it('no acepta HTTP 200 o recibo fuera de contrato como alta confirmada', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf(); const r = req('/api/guias', 'POST'); r.flush({ version: 1, operacionId: 90, guia: guia() });
    expect(f.reintentable()).toBe(true); expect(TestBed.inject(Router).url).toBe('/app/guias/nueva'); expect(TestBed.inject(GuiasService).tomarConfirmacion(120)).toBe('');
  });
  it('401 limpia borrador y selección y redirige a Login', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); csrf(); rechazar(req('/api/guias', 'POST'), 401); await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login')); expect(f.cliente()).toBeNull(); expect(f.form.controls.importeTotal.value).toBe('');
  });
  it('logout cancela preflight y borra todos los datos sin respuesta tardía', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); const token = req('/api/auth/csrf'); usuario.set(null); cierre.next(); expect(token.cancelled).toBe(true); expect(f.cliente()).toBeNull(); expect(f.form.controls.numeroGuia.value).toBe(''); mock.expectNone(r => r.method === 'POST');
  });
  it('Cancelar no escribe y respeta confirmación del borrador', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false); f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe('/app/guias/nueva');
    confirmar.mockReturnValue(true); f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe('/app/guias'); mock.expectNone(r => r.method !== 'GET');
  });
});
