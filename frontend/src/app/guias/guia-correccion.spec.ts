import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Rol, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { guiasCsrfInterceptor } from './guias-csrf.interceptor';
import { GuiasService } from './guias.service';
import { CorreccionDeGuia } from './guia-correccion';
import type { GuiaDetalle } from './guia-detalle.model';
import { cambiosGuia } from './correccion-guia.model';

const guia = (): GuiaDetalle => ({ id: 120, numeroGuia: '008831', clienteId: 50, vendedorId: 1,
  fechaEntrega: '2026-01-02', cantidadDocenas: 2, observaciones: 'Texto anterior', origen: 'NUEVA', version: 7,
  importeInicial: 100, saldoInicial: 100, importeVigente: 100, saldoPendiente: 100,
  estado: 'VIGENTE', operacionAnulacionId: null, fechaAnulacion: null });

describe('Corrección básica de guías con HTTP simulado', () => {
  let mock: HttpTestingController, cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'fixture', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes),
      provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor, guiasCsrfInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre,
        limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({ 'X-XSRF-TOKEN': 'fixture-anterior' }) } },
    ] }); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { try { mock.verify(); } finally { vi.restoreAllMocks(); } });
  const req = (url = '/api/guias/120', method = 'GET') => mock.expectOne(r => r.url === url && r.method === method);
  const csrf = (token = 'fixture-nuevo') => req('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token });
  const fallo = (r: ReturnType<typeof req>, status = 400, body: object = {}) => r.flush(body, { status, statusText: 'Error' });
  const instancia = (h: RouterTestingHarness): CorreccionDeGuia => h.fixture.debugElement.query(By.directive(CorreccionDeGuia)).componentInstance;
  async function abrir(g = guia()) {
    const h = await RouterTestingHarness.create('/app/guias/120/corregir'); req().flush(g); h.detectChanges(); return h;
  }
  function completar(f: CorreccionDeGuia) { f.form.patchValue({ cantidadDocenas: '3', motivo: ' Corregir transcripción ', confirmar: true }); }
  function enviar(f: CorreccionDeGuia) { f.guardar(); csrf(); return req('/api/guias/120', 'PATCH'); }
  async function detalle(h: RouterTestingHarness, g: GuiaDetalle = { ...guia(), cantidadDocenas: 3, version: 8 }) {
    await h.fixture.whenStable(); req().flush(g);
    req('/api/clientes/50').flush({ id: 50, nombre: 'Cliente simulado', activo: true, documento: null });
    req('/api/clientes/50/credito').flush({ clienteId: 50, creditoDisponibleTotal: 0 });
    req('/api/clientes/50/cobranzas').flush({ content: [], page: 0, size: 20, hasNext: false });
    if (usuario()?.rol !== 'VENDEDOR') req('/api/admin/clientes/50/movimientos-guias').flush({ clienteId: 50, filtros: { guiaId: 120 }, zonaNegocio: 'America/Lima', movimientos: { contenido: [], page: 0, size: 20, hasNext: false } });
    h.detectChanges();
  }
  it('precarga valores reales, sin consultar cobranzas ni asumir antecedentes por saldo', async () => {
    const h = await abrir({ ...guia(), saldoPendiente: 0 }); const f = instancia(h);
    expect(f.form.getRawValue()).toEqual({ cantidadDocenas: '2', fechaEntrega: '2026-01-02', observaciones: 'Texto anterior', motivo: '', confirmar: false });
    expect(f.base()?.version).toBe(7); expect(f.permitido()).toBe(true); expect(h.routeNativeElement?.textContent).toContain('incluso si ahora su neto es cero');
    mock.expectNone(r => r.url.includes('cobranzas') || r.method !== 'GET');
  });
  it.each([
    ['ADMINISTRADOR', 99, true], ['VENDEDOR', 1, true], ['VENDEDOR', 99, false], ['LECTOR', 1, false],
  ] as const)('enlace desde detalle para %s, vendedor %s: %s', async (rol, vendedorId, visible) => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await RouterTestingHarness.create('/app/guias/120'); await detalle(h, { ...guia(), vendedorId });
    expect(!!h.routeNativeElement?.querySelector('a[href="/app/guias/120/corregir"]')).toBe(visible);
    mock.expectNone(r => r.method !== 'GET');
  });
  it('rechaza una lectura incompleta antes de preparar cambios implícitos', async () => {
    const h = await abrir({ ...guia(), observaciones: undefined } as unknown as GuiaDetalle); expect(instancia(h).base()).toBeNull(); expect(h.routeNativeElement?.querySelector('form')).toBeNull();
  });
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR'])('%s envía docenas con versión vigente y omite campos intactos', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir(); const f = instancia(h); completar(f); const r = enviar(f);
    expect(r.request.body).toEqual({ version: 7, motivo: 'Corregir transcripción', cantidadDocenas: 3 });
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('fixture-nuevo'); expect(r.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/);
    expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false);
    r.flush({ version: 1, operacionId: 90, guia: { ...guia(), cantidadDocenas: 3, version: 8 } }); await detalle(h);
    expect(TestBed.inject(Router).url).toBe('/app/guias/120'); expect(h.routeNativeElement?.textContent).toContain('Datos de la guía corregidos');
  });
  it.each([
    { campo: 'fechaEntrega', valor: '2026-01-01', esperado: { fechaEntrega: '2026-01-01' } },
    { campo: 'observaciones', valor: ' Texto corregido ', esperado: { observaciones: 'Texto corregido' } },
    { campo: 'observaciones', valor: '', esperado: { observaciones: null } },
    { campo: 'observaciones', valor: '   ', esperado: { observaciones: null } },
  ] as const)('corrige $campo=$valor sin enviar otros campos', async ({ campo, valor, esperado }) => {
    const h = await abrir(); const f = instancia(h); f.form.patchValue({ [campo]: valor, motivo: 'Motivo', confirmar: true }); const r = enviar(f);
    expect(r.request.body).toEqual({ version: 7, motivo: 'Motivo', ...esperado }); fallo(r);
  });
  it('ausencia conserva y observaciones null se diferencia de ausencia', () => {
    expect(cambiosGuia(guia(), { cantidadDocenas: '2', fechaEntrega: '2026-01-02', observaciones: 'Texto anterior' })).toEqual({});
    expect(cambiosGuia(guia(), { cantidadDocenas: '2', fechaEntrega: '2026-01-02', observaciones: '' })).toEqual({ observaciones: null });
    expect(cambiosGuia({ ...guia(), observaciones: null }, { cantidadDocenas: '2', fechaEntrega: '2026-01-02', observaciones: ' ' })).toEqual({});
  });
  it('sin cambios o cambiando solo motivo no envía PATCH', async () => {
    const h = await abrir(); const f = instancia(h); f.form.patchValue({ motivo: 'Solo motivo', confirmar: true }); f.guardar();
    expect(f.aviso()).toContain('No hay cambios'); mock.expectNone('/api/auth/csrf'); h.detectChanges(); expect(h.routeNativeElement?.querySelector<HTMLButtonElement>('button[type=submit]')?.disabled).toBe(true);
  });
  it.each(['', ' ', 'x'.repeat(1001)])('motivo obligatorio y longitud válida (%s)', async motivo => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.motivo.setValue(motivo); f.guardar(); expect(f.form.controls.motivo.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('exige confirmación antes del envío', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.confirmar.setValue(false); f.guardar(); expect(f.form.controls.confirmar.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it.each(['', '0', '-1', '1.5', '2147483648', '1e2'])('no envía docenas inválidas o nulas: %j', async valor => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.cantidadDocenas.setValue(valor); f.guardar(); expect(f.form.controls.cantidadDocenas.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it.each(['', '2999-01-01', '2026-02-30'])('no envía fecha vacía, futura o inválida: %j', async valor => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.fechaEntrega.setValue(valor); f.guardar(); expect(f.form.controls.fechaEntrega.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('observaciones no admite más de 1000 caracteres', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.form.controls.observaciones.setValue('x'.repeat(1001)); f.guardar(); expect(f.form.controls.observaciones.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it.each([['VENDEDOR', 99, 'VIGENTE'], ['LECTOR', 1, 'VIGENTE'], ['ADMINISTRADOR', 1, 'ANULADA']] as const)('deniega formulario y servicio para %s, responsable %s, estado %s', async (rol, vendedorId, estado) => {
    usuario.update(u => u ? { ...u, rol } : null); const g = { ...guia(), vendedorId, estado, operacionAnulacionId: estado === 'ANULADA' ? 9 : null };
    const h = rol === 'LECTOR' ? await RouterTestingHarness.create('/app/guias/120/corregir') : await abrir(g);
    h.detectChanges(); expect(h.routeNativeElement?.querySelector('form')).toBeNull();
    let status = 0; TestBed.inject(GuiasService).corregir(g, { version: 7, motivo: 'Motivo', cantidadDocenas: 3 }, 'fixture').subscribe({ error: e => status = e.status }); expect(status).toBe(403); mock.expectNone('/api/auth/csrf');
  });
  it('ADMINISTRADOR puede intentar corregir una guía de otro vendedor', async () => {
    const h = await abrir({ ...guia(), vendedorId: 99 }); const f = instancia(h); completar(f); fallo(enviar(f)); expect(f.permitido()).toBe(true);
  });
  it.each([400, 403, 404, 409, 500, 503, 0])('maneja HTTP %s sin éxito, sin repetir y conservando borrador', async status => {
    const h = await abrir(); const f = instancia(h); completar(f); const r = enviar(f);
    if (status === 0) r.error(new ProgressEvent('error')); else fallo(r, status, { mensaje: 'secreto-fixture-no-mostrar' });
    expect(f.form.controls.cantidadDocenas.value).toBe('3'); expect(f.base()?.version).toBe(7); h.detectChanges();
    expect(h.routeNativeElement?.textContent).not.toContain('secreto-fixture-no-mostrar'); expect(f.error()).not.toBe(''); expect(TestBed.inject(Router).url).toContain('/corregir'); mock.expectNone('/api/auth/csrf');
  });
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR'])('409 por antecedentes neto cero conserva borrador para %s', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir({ ...guia(), saldoPendiente: 100 }); const f = instancia(h); completar(f); fallo(enviar(f), 409);
    expect(f.error()).toContain('antecedentes'); expect(f.error()).toContain('neto sea cero'); expect(f.bloqueado()).toBe(true); mock.expectNone(r => r.url.includes('cobranzas'));
  });
  it('409 permite consultar sin sobrescribir borrador y recargar solo tras confirmación', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); const anterior = enviar(f); fallo(anterior, 409);
    f.consultar(true); req().flush({ ...guia(), cantidadDocenas: 4, version: 9 }); expect(f.base()?.version).toBe(7); expect(f.form.controls.cantidadDocenas.value).toBe('3');
    const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false); f.usarActuales(); expect(f.base()?.version).toBe(7);
    confirmar.mockReturnValue(true); f.usarActuales(); expect(f.base()?.version).toBe(9); expect(f.form.controls.cantidadDocenas.value).toBe('4'); completar(f);
    const nuevo = enviar(f); expect(nuevo.request.body.version).toBe(9); expect(nuevo.request.headers.get('Idempotency-Key')).not.toBe(anterior.request.headers.get('Idempotency-Key')); fallo(nuevo);
  });
  it('respuesta perdida conserva clave/cuerpo inmutables y renueva CSRF para replay explícito', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); const anterior = enviar(f); anterior.error(new ProgressEvent('error'));
    f.form.patchValue({ cantidadDocenas: '99', motivo: 'Otro motivo' }); f.guardar(); mock.expectNone('/api/auth/csrf');
    f.consultar(true); req().flush({ ...guia(), cantidadDocenas: 3, version: 8 }); expect(TestBed.inject(Router).url).toContain('/corregir');
    f.guardar(true); csrf('fixture-renovado'); const replay = req('/api/guias/120', 'PATCH'); expect(replay.request.body).toEqual(anterior.request.body);
    expect(replay.request.headers.get('Idempotency-Key')).toBe(anterior.request.headers.get('Idempotency-Key')); expect(replay.request.headers.get('X-XSRF-TOKEN')).toBe('fixture-renovado');
    replay.flush({ version: 1, operacionId: 90, guia: { ...guia(), cantidadDocenas: 3, version: 8 } });
    // El GET posterior puede tener una versión aún más nueva que el recibo guardado.
    await detalle(h, { ...guia(), cantidadDocenas: 4, version: 9 }); expect(h.routeNativeElement?.textContent).toContain('Datos de la guía corregidos');
  });
  it('CSRF inválido permite únicamente reintento explícito con token nuevo', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); const primero = enviar(f); fallo(primero, 403, { codigo: 'CSRF_INVALIDO' });
    mock.expectNone('/api/auth/csrf'); expect(f.reintentable()).toBe(true); f.guardar(true); csrf('fixture-otro'); const segundo = req('/api/guias/120', 'PATCH'); expect(segundo.request.headers.get('Idempotency-Key')).toBe(primero.request.headers.get('Idempotency-Key')); fallo(segundo);
  });
  it('preflight CSRF inválido bloquea PATCH', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); req('/api/auth/csrf').flush({ headerName: 'incorrecta', token: 'fixture' }); mock.expectNone(r => r.method === 'PATCH'); expect(f.error()).toContain('No se pudo confirmar');
  });
  it('doble Guardar y navegación en curso no duplican token ni PATCH', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); f.guardar(); csrf(); const r = req('/api/guias/120', 'PATCH'); f.guardar(); f.cancelar();
    expect(f.puedeSalir()).toBe(false); expect(TestBed.inject(Router).url).toContain('/corregir'); mock.expectNone('/api/auth/csrf'); fallo(r);
  });
  it.each(['version-recibo', 'version-guia', 'id', 'campos', 'codigo-http'])('recibo incompatible %s no confirma éxito', async tipo => {
    const h = await abrir(); const f = instancia(h); completar(f); const r = enviar(f); const recibo = { version: 1, operacionId: 90, guia: { ...guia(), cantidadDocenas: 3, version: 8 } };
    if (tipo === 'version-recibo') recibo.version = 8;
    if (tipo === 'version-guia') recibo.guia.version = 7;
    if (tipo === 'id') recibo.guia.id = 121;
    if (tipo === 'campos') recibo.guia.cantidadDocenas = 2;
    r.flush(recibo, { status: tipo === 'codigo-http' ? 201 : 200, statusText: 'OK' }); expect(f.reintentable()).toBe(true); expect(TestBed.inject(Router).url).toContain('/corregir');
  });
  it('Cancelar descarta un borrador solo tras confirmación y no escribe', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false);
    f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toContain('/corregir'); confirmar.mockReturnValue(true);
    f.cancelar(); await detalle(h, guia()); expect(TestBed.inject(Router).url).toBe('/app/guias/120'); mock.expectNone(r => r.method !== 'GET');
  });
  it('avisa antes de perder clave al recargar o salir con resultado incierto', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); enviar(f).error(new ProgressEvent('error')); const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false);
    expect(f.puedeSalir()).toBe(false); expect(confirmar).toHaveBeenCalled(); const evento = new Event('beforeunload', { cancelable: true }) as BeforeUnloadEvent; f.antesDeSalir(evento); expect(evento.defaultPrevented).toBe(true);
  });
  it.each(['csrf', 'patch', 'comparacion'])('logout cancela %s y limpia borrador, guía y clave', async fase => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); const token = req('/api/auth/csrf');
    let pendiente = token;
    if (fase !== 'csrf') { token.flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'fixture' }); pendiente = req('/api/guias/120', 'PATCH'); }
    if (fase === 'comparacion') { fallo(pendiente, 409); f.consultar(true); pendiente = req(); }
    usuario.set(null); cierre.next(); expect(pendiente.cancelled).toBe(true); expect(f.base()).toBeNull(); expect(f.actuales()).toBeNull(); expect(f.form.controls.motivo.value).toBe(''); expect(f.form.controls.cantidadDocenas.value).toBe('');
    f.guardar(true); mock.expectNone('/api/auth/csrf'); expect(f.puedeSalir()).toBe(true);
  });
  it('401 limpia la sesión mediante el interceptor existente', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); fallo(enviar(f), 401); await h.fixture.whenStable(); expect(usuario()).toBeNull(); expect(f.base()).toBeNull(); expect(TestBed.inject(Router).url).toBe('/login');
  });
  it.each(['0', 'abc', '2147483648'])('ID inválido %s no consulta ni escribe', async id => {
    await RouterTestingHarness.create(`/app/guias/${id}/corregir`); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('servicio proyecta exclusivamente campos autorizados', () => {
    const datos = { version: 7, motivo: 'Motivo', cantidadDocenas: 3, clienteId: 99, numeroGuia: '999999', importeTotal: 999, estado: 'ANULADA' };
    TestBed.inject(GuiasService).corregir(guia(), datos, 'fixture').subscribe({ error: () => {} }); csrf(); const r = req('/api/guias/120', 'PATCH'); expect(r.request.body).toEqual({ version: 7, motivo: 'Motivo', cantidadDocenas: 3 }); fallo(r);
  });
});
