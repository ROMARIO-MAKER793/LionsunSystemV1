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
import { guiasCsrfInterceptor } from './guias-csrf.interceptor';
import { OperacionDeGuia } from './guia-operacion';
import { OperacionesGuiaService } from './operaciones-guia.service';
import { TipoOperacionGuia, jsonComandoGuia, leerGuiaFinanciera, leerReciboGuia, penExacto } from './operacion-guia.model';

const guia = () => ({ id: 130, clienteId: 50, vendedorId: 1, numeroGuia: '008842', fechaEntrega: '2026-01-02', cantidadDocenas: 2, observaciones: 'Original', origen: 'NUEVA',
  importeInicial: 100, saldoInicial: 100, importeVigente: 100, saldoPendiente: 100, version: 7, estado: 'VIGENTE', operacionAnulacionId: null as number | null, fechaAnulacion: null as string | null });
const liberaciones = () => [{ compensacionId: 42, aplicacionId: 22, pagoId: 2, monto: 10 }, { compensacionId: 41, aplicacionId: 11, pagoId: 1, monto: 10 }];
const monetario = (importe = 80, v2 = false) => ({ version: v2 ? 2 : 1, operacionId: 90, guia: { ...guia(), importeVigente: importe, saldoPendiente: v2 ? 0 : importe, version: 8 },
  ...(v2 ? { clienteId: 50, actorId: 1, motivo: 'Motivo', importeAnterior: 100, nuevoImporte: 80, diferencia: -20, ajusteId: 30,
    aplicadoAnterior: 100, aplicadoFinal: 80, saldoPendienteFinal: 0, compensaciones: liberaciones(), creditoLiberado: 20,
    fechaEfectiva: '2026-11-27', registradoEn: '2026-11-27T16:00:00Z', versionGuia: 8 } : {}) });
const anulacion = (conAplicaciones = false) => ({ version: 1, operacionId: 91, guiaId: 130, clienteId: 50, numeroGuia: '008842', actorId: 1, motivo: 'Motivo',
  registradoEn: '2026-11-27T16:00:00Z', fechaEfectiva: '2026-11-27', versionAnterior: 7, versionFinal: 8, obligacionAnterior: 100,
  ajusteId: 31, importeAjuste: 100, compensaciones: conAplicaciones ? [{ compensacionId: 43, aplicacionId: 23, pagoId: 3, monto: 40 }] : [],
  creditoLiberado: conAplicaciones ? 40 : 0, obligacionFinal: 0, saldoFinal: 0 });

describe('Importe y anulación de guías: contratos reales con HTTP simulado', () => {
  let mock: HttpTestingController, cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'fixture', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor, guiasCsrfInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre,
        limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({ 'X-XSRF-TOKEN': 'fixture-anterior' }) } },
    ] }); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { try { mock.verify(); } finally { vi.restoreAllMocks(); } });
  const req = (url = '/api/guias/130', method = 'GET') => mock.expectOne(r => r.url === url && r.method === method);
  const ruta = (tipo: TipoOperacionGuia) => `/app/guias/130/${tipo === 'importe' ? 'importe' : 'anular'}`;
  const instancia = (h: RouterTestingHarness): OperacionDeGuia => h.fixture.debugElement.query(By.directive(OperacionDeGuia)).componentInstance;
  const csrf = (token = 'fixture-nuevo') => req('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token });
  const fallo = (r: ReturnType<typeof req>, status = 400, body: object = {}) => r.flush(JSON.stringify(body), { status, statusText: 'Error' });
  const nombre = () => req('/api/clientes/50').flush({ id: 50, nombre: 'Cliente ficticio B2', activo: true, documento: null });
  async function abrir(tipo: TipoOperacionGuia = 'importe', g = guia(), json = JSON.stringify(g)) {
    const h = await RouterTestingHarness.create(ruta(tipo)); const r = req(); expect(r.request.responseType).toBe('text'); r.flush(json); nombre(); h.detectChanges(); return h;
  }
  function completar(f: OperacionDeGuia, importe = '80.00') { f.form.patchValue({ nuevoImporte: importe, motivo: 'Motivo', confirmar: true }); }
  it('la corrección histórica acepta original desconocido y exige administrador aunque conste vendedor', async () => {
    const g = { ...guia(), origen: 'HISTORICA', importeInicial: null, saldoInicial: 600,
      aperturaHistorica: { fechaCorte: '2026-11-01', pagoPrevioDocumentado: null } };
    const h = await abrir('importe', guia(), JSON.stringify(g));
    expect(h.routeNativeElement?.textContent).toContain('Nueva obligación vigente');
    expect(instancia(h).permitido()).toBe(true);
    usuario.update(u => u ? { ...u, rol: 'VENDEDOR' } : null);
    expect(instancia(h).permitido()).toBe(false);
  });
  function enviar(f: OperacionDeGuia) { f.guardar(); csrf(); return req(f.tipo === 'importe' ? '/api/guias/130/importe' : '/api/admin/guias/130/anulacion', f.tipo === 'importe' ? 'PATCH' : 'POST'); }
  async function detalle(h: RouterTestingHarness, g = { ...guia(), importeVigente: 80, saldoPendiente: 80, version: 8 }) {
    await h.fixture.whenStable(); req().flush(g); nombre();
    req('/api/clientes/50/credito').flush({ clienteId: 50, creditoDisponibleTotal: 20 });
    req('/api/clientes/50/cobranzas').flush({ content: [], page: 0, size: 20, hasNext: false });
    if (usuario()?.rol !== 'VENDEDOR') req('/api/admin/clientes/50/movimientos-guias').flush({ clienteId: 50, filtros: { guiaId: 130 }, zonaNegocio: 'America/Lima', movimientos: { contenido: [], page: 0, size: 20, hasNext: false } }); h.detectChanges();
  }
  it.each(['A', 'B'] as const)('UX043B3-%s: pago original, aplicación neta, crédito y ajustes se presentan desde sus DTO', async caso => {
    // Dos entornos HTTP independientes. Valores fijos del contrato, sin cálculo financiero en el test.
    const a = caso === 'A';
    const escenario = a
      ? { tipo: 'importe' as const, pago: 80, pendienteAntes: 20, neto: 50, credito: 30, vigente: 50, ajuste: 50, variacion: -50, tipoAjuste: 'CORRECCION_ABONO', operacion: 90 }
      : { tipo: 'anulacion' as const, pago: 60, pendienteAntes: 40, neto: 0, credito: 60, vigente: 0, ajuste: 100, variacion: -100, tipoAjuste: 'ANULACION', operacion: 91 };
    const h = await abrir(escenario.tipo, { ...guia(), saldoPendiente: escenario.pendienteAntes }); const f = instancia(h); completar(f, '50.00');
    const compensacion = { compensacionId: 44, aplicacionId: 24, pagoId: 4, monto: escenario.credito };
    const despues = { ...guia(), importeVigente: escenario.vigente, saldoPendiente: 0, version: 8,
      estado: a ? 'VIGENTE' : 'ANULADA', operacionAnulacionId: a ? null : 91, fechaAnulacion: a ? null : '2026-11-27' };
    const recibo = a
      ? { ...monetario(50, true), guia: despues, nuevoImporte: 50, diferencia: -50, aplicadoAnterior: 80, aplicadoFinal: 50,
          compensaciones: [compensacion], creditoLiberado: 30 }
      : { ...anulacion(), compensaciones: [compensacion], creditoLiberado: 60 };
    const escritura = enviar(f);
    expect(escritura.request.body).toBe(a ? '{"version":7,"motivo":"Motivo","nuevoImporte":50.00}' : '{"version":7,"motivo":"Motivo"}');
    escritura.flush(JSON.stringify(recibo), { status: a ? 200 : 201, statusText: 'OK' });
    await h.fixture.whenStable(); req().flush(despues); nombre();
    req('/api/clientes/50/credito').flush({ clienteId: 50, creditoDisponibleTotal: escenario.credito, page: 0, size: 20, hasNext: false,
      content: [{ pagoId: 4, codigoPago: 'PAGO-UX043B3', cobranzaId: 104, operacionId: 89, fechaPago: '2026-11-27', montoOriginal: escenario.pago, aplicadoNeto: escenario.neto, disponible: escenario.credito }] });
    req('/api/clientes/50/cobranzas').flush({ page: 0, size: 20, hasNext: false, content: [{ cobranzaId: 104,
      cliente: { id: 50, nombre: 'Cliente ficticio B3' }, responsable: { id: 1, nombre: 'Responsable original' }, registradoEn: '2026-11-27T15:00:00Z',
      pago: { pagoId: 4, codigoPago: 'PAGO-UX043B3', monto: escenario.pago, metodoPago: 'EFECTIVO', fechaPago: '2026-11-27', estado: 'VIGENTE', reversion: null,
        aplicaciones: [{ aplicacionId: 24, guiaId: 130, numeroGuia: '008842', importeAplicado: escenario.pago, importeNeto: escenario.neto,
          fechaAplicacion: '2026-11-27', operacionId: 89, origen: 'INICIAL', secuencia: 1, actorId: 1, tipoOperacion: 'REGISTRAR_COBRANZA', registradoEn: '2026-11-27T15:00:00Z',
          compensaciones: [{ compensacionId: 44, operacionId: escenario.operacion, actorId: 1, fechaEfectiva: '2026-11-27', registradoEn: '2026-11-27T16:00:00Z', importe: escenario.credito }] }] } }] });
    const movimiento = { guiaId: 130, numeroGuia: '008842', secuencia: 1, actor: { id: 1, nombre: 'Actor confirmado' }, registradoEn: '2026-11-27T16:00:00Z', fechaEfectiva: '2026-11-27' };
    req('/api/admin/clientes/50/movimientos-guias').flush({ clienteId: 50, filtros: { guiaId: 130 }, zonaNegocio: 'America/Lima',
      movimientos: { page: 0, size: 20, hasNext: false, totalElementos: 2, totalPaginas: 1, contenido: [
        { ...movimiento, ajusteId: 30, tipo: escenario.tipoAjuste, monto: escenario.ajuste, variacionObligacion: escenario.variacion,
          operacionId: escenario.operacion, tipoOperacion: a ? 'CORREGIR_IMPORTE_GUIA' : 'ANULAR_GUIA', motivo: 'Motivo' },
        { ...movimiento, ajusteId: 29, tipo: 'INICIAL', monto: 100, variacionObligacion: 100, operacionId: 88, tipoOperacion: 'REGISTRAR_GUIA', motivo: null },
      ] } });
    h.detectChanges(); const host = h.routeNativeElement!; const resultado = host.querySelector('.resultado-operacion')!;
    expect(resultado.textContent).toContain(a ? 'Importe corregido' : 'Anulación confirmada');
    expect(resultado.textContent).toContain(`Crédito liberado por esta operación: S/ ${a ? '30.00' : '60.00'}`);
    expect(resultado.textContent).toContain('no es un ingreso nuevo ni su crédito disponible total');
    expect(host.querySelectorAll('.cobranza').length).toBe(1); // Un pago original, no un ingreso por compensación.
    expect(host.querySelector('.cobranza')?.textContent).toContain(`Importe original del pago: S/ ${a ? '80.00' : '60.00'}`);
    expect(host.querySelector('.cobranza')?.textContent).toContain('Pago vigente'); expect(host.querySelector('.reversion')).toBeNull();
    expect(host.querySelector('.cobranza tbody tr')?.textContent).toContain(a ? '50.00' : '0.00');
    expect(host.querySelectorAll('.compensacion').length).toBe(1); expect(host.querySelector('.compensacion')?.textContent).toContain(a ? '30.00' : '60.00');
    expect(host.querySelector('.resumen')?.textContent).toContain(a ? '30.00' : '60.00');
    expect(host.textContent).toContain('Registro inicial'); expect(host.textContent).toContain(a ? 'Corrección de abono' : 'Anulación');
    expect(host.querySelector('.identidad')?.textContent).toContain('008842');
    if (!a) { expect(host.querySelector('.identidad')?.textContent).toContain('Anulada'); expect(host.querySelector('a[href="/app/guias/130/anular"]')).toBeNull(); }
    mock.expectNone(r => r.method !== 'GET');
  });
  it('precarga importe exacto y nombre real, sin inferir antecedentes desde cobranzas', async () => {
    const h = await abrir(); const f = instancia(h); expect(f.form.controls.nuevoImporte.value).toBe('100.00'); expect(f.base()?.version).toBe(7);
    expect(h.routeNativeElement?.textContent).toContain('Cliente ficticio B2'); mock.expectNone(r => r.url.includes('cobranzas'));
  });
  it.each([120, 80])('aumento/reducción sin pagos a %s usa PATCH 200 y recibo v1', async importe => {
    const h = await abrir(); const f = instancia(h); completar(f, `${importe}.00`); const r = enviar(f);
    expect(r.request.body).toBe(`{"version":7,"motivo":"Motivo","nuevoImporte":${importe}.00}`);
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('fixture-nuevo'); expect(r.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/); expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false);
    r.flush(JSON.stringify(monetario(importe))); await detalle(h, { ...guia(), importeVigente: importe, saldoPendiente: importe, version: 8 });
    expect(h.routeNativeElement?.textContent).toContain('Importe corregido'); expect(h.routeNativeElement?.textContent).not.toContain('Crédito liberado por esta operación');
  });
  it('v2 conserva compensaciones más recientes primero y muestra crédito sin recalcular ni duplicar ingresos', async () => {
    const h = await abrir('importe', { ...guia(), saldoPendiente: 0 }); const f = instancia(h); completar(f); enviar(f).flush(JSON.stringify(monetario(80, true)));
    await detalle(h, { ...guia(), importeVigente: 80, saldoPendiente: 0, version: 8 });
    const resultado = h.routeNativeElement!.querySelector('.resultado-operacion')!; const lista = Array.from(resultado.querySelectorAll('li')).map(e => e.textContent);
    expect(lista[0]).toContain('Aplicación ID 22'); expect(lista[1]).toContain('Aplicación ID 11'); expect(resultado.textContent).toContain('S/ 20.00');
    expect(resultado.textContent).toContain('no es un ingreso nuevo'); expect(resultado.textContent).toContain('Aplicado después'); mock.expectNone(r => r.method !== 'GET');
  });
  it('v2 también admite corrección con antecedentes y sin liberación', async () => {
    const h = await abrir('importe', { ...guia(), saldoPendiente: 0 }); const f = instancia(h); completar(f, '120');
    const recibo = { ...monetario(120, true), nuevoImporte: 120, diferencia: 20, aplicadoFinal: 100, saldoPendienteFinal: 20, compensaciones: [], creditoLiberado: 0, guia: { ...guia(), importeVigente: 120, saldoPendiente: 20, version: 8 } };
    enviar(f).flush(JSON.stringify(recibo)); await detalle(h, recibo.guia); expect(h.routeNativeElement?.querySelector('.resultado-operacion')?.textContent).toContain('Crédito liberado por esta operación: S/ 0.00');
  });
  it('mantiene centavos de todo el rango decimal19,2 al leer, precargar, comparar y enviar', async () => {
    const json = JSON.stringify(guia()).replace('"importeVigente":100', '"importeVigente":99999999999999999.98'); const h = await abrir('importe', guia(), json); const f = instancia(h);
    expect(f.form.controls.nuevoImporte.value).toBe('99999999999999999.98'); completar(f, '99999999999999999.99'); const r = enviar(f);
    expect(r.request.body).toContain('"nuevoImporte":99999999999999999.99}'); expect(penExacto(f.base()!.importeVigente)).toBe('S/ 99,999,999,999,999,999.98'); fallo(r);
  });
  it('tokenización respeta textos escapados que contienen cifras y nombres de campos', () => {
    const g = { ...guia(), observaciones: 'Texto "importeVigente":99999999999999999.99 y \\ 123\nÑ' }; expect(leerGuiaFinanciera(JSON.stringify(g)).observaciones).toBe(g.observaciones);
  });
  it.each(['"80.00"', '{"numeroJson":"80.00"}'])('rechaza importe de respuesta con tipo incompatible %s', valor => {
    expect(() => leerGuiaFinanciera(JSON.stringify(guia()).replace('"importeVigente":100', `"importeVigente":${valor}`))).toThrow();
  });
  it.each(['', '0', '-1', '1.001', '1e3', '1,50', '100000000000000000.00'])('importe inválido %j no escribe', async importe => {
    const h = await abrir(); const f = instancia(h); completar(f, importe); f.guardar(); expect(f.form.controls.nuevoImporte.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('importe equivalente y cambios solo de motivo no generan operación', async () => {
    const h = await abrir(); const f = instancia(h); completar(f, '00100.0'); f.guardar(); expect(f.aviso()).toContain('no cambió'); mock.expectNone('/api/auth/csrf');
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s exige motivo y confirmación', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); f.form.controls.motivo.setValue(' '); f.guardar(); expect(f.form.controls.motivo.invalid).toBe(true);
    f.form.controls.motivo.setValue('x'.repeat(1001)); f.guardar(); expect(f.form.controls.motivo.invalid).toBe(true);
    f.form.patchValue({ motivo: 'Motivo', confirmar: false }); f.guardar(); expect(f.form.controls.confirmar.invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it.each([false, true])('anulación con aplicaciones=%s valida recibo propio v1 y refresca estado/historial/crédito', async conAplicaciones => {
    const h = await abrir('anulacion', { ...guia(), saldoPendiente: conAplicaciones ? 60 : 100 }); const f = instancia(h); completar(f);
    expect(h.routeNativeElement?.textContent).toContain('los pagos originales y el historial'); expect(h.routeNativeElement?.querySelector('#operacion-importe')).toBeNull();
    const r = enviar(f); expect(r.request.body).toBe('{"version":7,"motivo":"Motivo"}'); r.flush(JSON.stringify(anulacion(conAplicaciones)), { status: 201, statusText: 'Created' });
    await detalle(h, { ...guia(), version: 8, estado: 'ANULADA', importeVigente: 0, saldoPendiente: 0, operacionAnulacionId: 91, fechaAnulacion: '2026-11-27' });
    expect(h.routeNativeElement?.textContent).toContain('Anulación confirmada'); expect(h.routeNativeElement?.querySelector('.identidad')?.textContent).toContain('Anulada');
    expect(h.routeNativeElement?.querySelector('a[href="/app/guias/130/anular"]')).toBeNull(); expect(h.routeNativeElement?.querySelector('.resultado-operacion')?.textContent).toContain(conAplicaciones ? 'S/ 40.00' : 'S/ 0.00');
  });
  it('guía anulada no permite otra anulación ni corrección', async () => {
    const h = await abrir('anulacion', { ...guia(), estado: 'ANULADA', operacionAnulacionId: 91, fechaAnulacion: '2026-11-27', importeVigente: 0, saldoPendiente: 0 }); const f = instancia(h);
    expect(h.routeNativeElement?.querySelector('form')).toBeNull(); completar(f); f.guardar(); mock.expectNone('/api/auth/csrf');
  });
  it.each([
    ['ADMINISTRADOR', 99, true, true], ['VENDEDOR', 1, true, false], ['VENDEDOR', 99, false, false], ['LECTOR', 1, false, false],
  ] as const)('acciones de %s, responsable %s respetan permisos conocidos', async (rol, vendedorId, importe, anular) => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await RouterTestingHarness.create('/app/guias/130'); await detalle(h, { ...guia(), vendedorId });
    expect(!!h.routeNativeElement?.querySelector('a[href="/app/guias/130/importe"]')).toBe(importe); expect(!!h.routeNativeElement?.querySelector('a[href="/app/guias/130/anular"]')).toBe(anular);
  });
  it.each([['VENDEDOR', 'anulacion'], ['LECTOR', 'anulacion'], ['LECTOR', 'importe']] as const)('%s no abre ni envía %s por ruta directa o servicio', async (rol, tipo) => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await RouterTestingHarness.create(ruta(tipo)); h.detectChanges(); expect(h.routeNativeElement?.querySelector('form')).toBeNull();
    let status = 0; TestBed.inject(OperacionesGuiaService).ejecutar(tipo, leerGuiaFinanciera(JSON.stringify(guia())), { version: 7, motivo: 'Motivo', nuevoImporte: '80' }, 'fixture').subscribe({ error: e => status = e.status }); expect(status).toBe(403); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('vendedor propio con antecedentes neto cero conserva rechazo del backend sin inferir permiso por saldo', async () => {
    usuario.update(u => u ? { ...u, rol: 'VENDEDOR' } : null); const h = await abrir(); const f = instancia(h); completar(f); fallo(enviar(f), 409);
    expect(f.error()).toContain('antecedentes'); expect(f.base()?.version).toBe(7); expect(f.bloqueado()).toBe(true); mock.expectNone(r => r.url.includes('cobranzas'));
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s evita doble envío y bloquea navegación en curso', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); f.guardar(); f.guardar(); csrf(); const r = req(tipo === 'importe' ? '/api/guias/130/importe' : '/api/admin/guias/130/anulacion', tipo === 'importe' ? 'PATCH' : 'POST');
    f.guardar(); f.cancelar(); expect(f.puedeSalir()).toBe(false); mock.expectNone('/api/auth/csrf'); fallo(r);
  });
  it.each([400, 403, 404, 409, 500, 503, 0])('HTTP %s conserva borrador sin éxito ni repetición automática', async status => {
    const h = await abrir(); const f = instancia(h); completar(f); const r = enviar(f); if (status === 0) r.error(new ProgressEvent('error')); else fallo(r, status, { mensaje: 'dato-privado-no-mostrar' });
    expect(f.form.controls.nuevoImporte.value).toBe('80.00'); expect(f.base()?.version).toBe(7); h.detectChanges(); expect(h.routeNativeElement?.textContent).not.toContain('dato-privado-no-mostrar');
    expect(TestBed.inject(Router).url).toBe(ruta('importe')); mock.expectNone('/api/auth/csrf');
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s conserva intento incierto, permite GET y replay exacto aun con estado posterior diferente', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); const anterior = enviar(f); anterior.error(new ProgressEvent('error')); f.form.patchValue({ nuevoImporte: '99.99', motivo: 'Cambiado' }); f.guardar(); mock.expectNone('/api/auth/csrf');
    f.consultar(true); req().flush(JSON.stringify({ ...guia(), version: 9 })); expect(f.base()?.version).toBe(7); expect(TestBed.inject(Router).url).toBe(ruta(tipo));
    f.guardar(true); csrf('fixture-otro'); const replay = req(tipo === 'importe' ? '/api/guias/130/importe' : '/api/admin/guias/130/anulacion', tipo === 'importe' ? 'PATCH' : 'POST');
    expect(replay.request.body).toBe(anterior.request.body); expect(replay.request.headers.get('Idempotency-Key')).toBe(anterior.request.headers.get('Idempotency-Key')); expect(replay.request.headers.get('X-XSRF-TOKEN')).toBe('fixture-otro');
    replay.flush(JSON.stringify(tipo === 'importe' ? monetario() : anulacion()), { status: tipo === 'importe' ? 200 : 201, statusText: 'OK' });
    await detalle(h, { ...guia(), importeVigente: 90, saldoPendiente: 90, version: 9 }); expect(h.routeNativeElement?.querySelector('.resumen')?.textContent).toContain('90.00');
  });
  it('409 conserva borrador y solo cambia versión/clave tras recarga expresamente confirmada', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); const anterior = enviar(f); fallo(anterior, 409); f.consultar(true); req().flush(JSON.stringify({ ...guia(), version: 9, importeVigente: 110 }));
    expect(f.form.controls.nuevoImporte.value).toBe('80.00'); expect(f.base()?.version).toBe(7); const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false); f.usarActuales(); expect(f.base()?.version).toBe(7);
    confirmar.mockReturnValue(true); f.usarActuales(); nombre(); expect(f.base()?.version).toBe(9); completar(f); const nuevo = enviar(f); expect(JSON.parse(nuevo.request.body).version).toBe(9); expect(nuevo.request.headers.get('Idempotency-Key')).not.toBe(anterior.request.headers.get('Idempotency-Key')); fallo(nuevo);
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s renueva CSRF tras rechazo explícito sin repetir automáticamente', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); const anterior = enviar(f); fallo(anterior, 403, { codigo: 'CSRF_INVALIDO' }); expect(f.reintentable()).toBe(true); mock.expectNone('/api/auth/csrf');
    f.guardar(true); csrf('fixture-renovado'); const siguiente = req(tipo === 'importe' ? '/api/guias/130/importe' : '/api/admin/guias/130/anulacion', tipo === 'importe' ? 'PATCH' : 'POST'); expect(siguiente.request.body).toBe(anterior.request.body); fallo(siguiente);
  });
  it('preflight inválido no envía una operación', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); f.guardar(); req('/api/auth/csrf').flush({ headerName: 'invalida', token: 'fixture' }); mock.expectNone(r => r.method !== 'GET'); expect(f.reintentable()).toBe(true);
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s cancela sin escribir y confirma descarte de borrador', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false); f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe(ruta(tipo));
    confirmar.mockReturnValue(true); f.cancelar(); await detalle(h, guia()); mock.expectNone(r => r.method !== 'GET');
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s maneja 401 limpiando sesión y formulario', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); fallo(enviar(f), 401); await h.fixture.whenStable(); expect(usuario()).toBeNull(); expect(f.base()).toBeNull(); expect(TestBed.inject(Router).url).toBe('/login');
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s limpia borrador y cancela preflight al cerrar sesión', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); f.guardar(); const pendiente = req('/api/auth/csrf'); usuario.set(null); cierre.next(); expect(pendiente.cancelled).toBe(true); expect(f.base()).toBeNull(); expect(f.actuales()).toBeNull(); expect(f.cliente()).toBe(''); expect(f.form.controls.nuevoImporte.value).toBe(''); f.guardar(true); mock.expectNone('/api/auth/csrf');
  });
  it('logout después de confirmar elimina el resultado financiero temporal del detalle', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); enviar(f).flush(JSON.stringify(monetario())); await detalle(h); usuario.set(null); cierre.next(); h.detectChanges(); expect(h.routeNativeElement?.querySelector('.resultado-operacion')).toBeNull(); expect(TestBed.inject(OperacionesGuiaService).tomarResultado(130)).toBeNull();
  });
  it('rechaza recibo monetario mal formado sin navegar ni mostrar éxito', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); enviar(f).flush('{"version":2}'); expect(f.reintentable()).toBe(true); expect(TestBed.inject(Router).url).toBe(ruta('importe'));
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s rechaza un código HTTP incompatible aunque el cuerpo parezca válido', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); enviar(f).flush(JSON.stringify(tipo === 'importe' ? monetario() : anulacion()), { status: tipo === 'importe' ? 201 : 200, statusText: 'OK' });
    expect(f.reintentable()).toBe(true); expect(TestBed.inject(Router).url).toBe(ruta(tipo));
  });
  it('reconoce un recibo v1 con centavos extremos sin pérdida de precisión', () => {
    const jsonBase = JSON.stringify(guia()).replace('"importeVigente":100', '"importeVigente":99999999999999999.98');
    const jsonRecibo = JSON.stringify(monetario()).replace('"importeVigente":80', '"importeVigente":99999999999999999.99').replace('"saldoPendiente":80', '"saldoPendiente":99999999999999999.99');
    const r = leerReciboGuia(jsonRecibo, 'importe', leerGuiaFinanciera(jsonBase), { version: 7, motivo: 'Motivo', nuevoImporte: '99999999999999999.99' }, 1);
    expect(r.importes[0].valor).toBe('99999999999999999.99');
  });
  it('doble anulación rechazada por backend conserva borrador sin confirmar ni reenviar', async () => {
    const h = await abrir('anulacion'); const f = instancia(h); completar(f); fallo(enviar(f), 409); f.consultar(true);
    req().flush(JSON.stringify({ ...guia(), estado: 'ANULADA', version: 8, importeVigente: 0, saldoPendiente: 0, operacionAnulacionId: 91, fechaAnulacion: '2026-11-27' }));
    expect(f.form.controls.motivo.value).toBe('Motivo'); expect(f.base()?.version).toBe(7); expect(TestBed.inject(Router).url).toBe(ruta('anulacion')); mock.expectNone(r => r.method !== 'GET');
  });
  it.each<TipoOperacionGuia>(['importe', 'anulacion'])('%s cancela escritura pendiente al cerrar sesión', async tipo => {
    const h = await abrir(tipo); const f = instancia(h); completar(f); const pendiente = enviar(f); usuario.set(null); cierre.next();
    expect(pendiente.cancelled).toBe(true); expect(f.base()).toBeNull(); expect(f.form.controls.motivo.value).toBe(''); f.guardar(true); mock.expectNone('/api/auth/csrf');
  });
  it('fallo del GET posterior no repite una escritura ya confirmada', async () => {
    const h = await abrir(); const f = instancia(h); completar(f); enviar(f).flush(JSON.stringify(monetario())); await h.fixture.whenStable(); fallo(req(), 503);
    h.detectChanges(); expect(h.routeNativeElement?.querySelector('.resultado-operacion')?.textContent).toContain('Importe corregido'); expect(TestBed.inject(Router).url).toBe('/app/guias/130'); mock.expectNone(r => r.method !== 'GET');
  });
  it.each(['contrato', 'version', 'guia', 'importe', 'compensaciones', 'credito', 'actor', 'motivo'])('recibo v2 incompatible: %s', campo => {
    const r = monetario(80, true) as unknown as Record<string, unknown>;
    if (campo === 'contrato') r['version'] = 3;
    if (campo === 'version') r['versionGuia'] = 7;
    if (campo === 'guia') (r['guia'] as Record<string, unknown>)['id'] = 999;
    if (campo === 'importe') r['nuevoImporte'] = 70;
    if (campo === 'compensaciones') r['compensaciones'] = [{ ...liberaciones()[0], monto: 0 }];
    if (campo === 'credito') delete r['creditoLiberado'];
    if (campo === 'actor') r['actorId'] = 99;
    if (campo === 'motivo') r['motivo'] = 'Otro';
    expect(() => leerReciboGuia(JSON.stringify(r), 'importe', leerGuiaFinanciera(JSON.stringify(guia())), { version: 7, motivo: 'Motivo', nuevoImporte: '80' }, 1)).toThrow();
  });
  it.each(['contrato', 'version', 'guia', 'cliente', 'numero', 'saldo', 'compensaciones'])('recibo de anulación incompatible: %s', campo => {
    const r = anulacion() as Record<string, unknown>;
    if (campo === 'contrato') r['version'] = 2;
    if (campo === 'version') r['versionAnterior'] = 6;
    if (campo === 'guia') r['guiaId'] = 999;
    if (campo === 'cliente') r['clienteId'] = 99;
    if (campo === 'numero') r['numeroGuia'] = '999999';
    if (campo === 'saldo') r['saldoFinal'] = 1;
    if (campo === 'compensaciones') delete r['compensaciones'];
    expect(() => leerReciboGuia(JSON.stringify(r), 'anulacion', leerGuiaFinanciera(JSON.stringify(guia())), { version: 7, motivo: 'Motivo' }, 1)).toThrow();
  });
  it('serializadores excluyen campos ajenos y no usan importe en anulación', () => {
    const c = { version: 7, motivo: 'Motivo', nuevoImporte: '80', clienteId: 99, cantidadDocenas: 9 }; expect(jsonComandoGuia('anulacion', c)).toBe('{"version":7,"motivo":"Motivo"}'); expect(jsonComandoGuia('importe', c)).toBe('{"version":7,"motivo":"Motivo","nuevoImporte":80.00}');
  });
});
