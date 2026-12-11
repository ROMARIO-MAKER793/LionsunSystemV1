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
import { GuiasService } from './guias.service';
import { DetalleGuia } from './guia-detalle';
import type { GuiaDetalle, HistorialGuia } from './guia-detalle.model';
import type { CobranzaCliente } from '../clientes/ficha-cliente.model';

const guia = (id = 11, numero = '000012', clienteId = 1): GuiaDetalle => ({ id, numeroGuia: numero, clienteId, fechaEntrega: '2026-11-25', importeVigente: 200, saldoPendiente: 120, estado: 'VIGENTE', vendedorId: 5, cantidadDocenas: 1, observaciones: null, origen: 'OPERATIVA', importeInicial: 200, saldoInicial: 200, version: 0, operacionAnulacionId: null, fechaAnulacion: null });
const cliente = (id = 1) => ({ id, nombre: `Cliente de respuesta ${id}`, documento: null, activo: true });
const pagina = <T>(content: T[], page = 0, hasNext = false) => ({ content, page, size: 20, hasNext });
const cobro = (guiaId = 11, clienteId = 1): CobranzaCliente => ({ cobranzaId: 8, cliente: { id: clienteId, nombre: cliente(clienteId).nombre }, responsable: { id: 7, nombre: 'Responsable del ingreso' }, registradoEn: '2026-11-26T02:00:00Z',
  pago: { pagoId: 9, codigoPago: 'PAGO-FICTICIO', monto: 80, metodoPago: 'EFECTIVO', fechaPago: '2026-11-25', estado: 'VIGENTE', reversion: null,
    aplicaciones: [{ aplicacionId: 6, guiaId, numeroGuia: '000012', importeAplicado: 80, importeNeto: 80, fechaAplicacion: '2026-11-25', operacionId: 10, origen: 'INICIAL', tipoOperacion: 'REGISTRAR_COBRANZA', registradoEn: '2026-11-26T02:00:00Z', actorId: 7, compensaciones: [] }] } });
const historial = (id = 11, clienteId = 1, page = 0, hasNext = false): HistorialGuia => ({ clienteId, filtros: { guiaId: id }, zonaNegocio: 'America/Lima', consultadoEn: '2026-11-26T02:00:00Z',
  movimientos: { contenido: [{ ajusteId: 1, tipo: 'INICIAL', guiaId: id, numeroGuia: '000012', monto: 200, variacionObligacion: 200, fechaEfectiva: '2026-11-25', operacionId: 1, tipoOperacion: 'REGISTRAR_GUIA', secuencia: 1, actor: { id: 7, nombre: 'Actor de respuesta' }, registradoEn: '2026-11-26T02:00:00Z', motivo: null }], page, size: 20, totalElementos: 1, totalPaginas: 1, hasNext } });
describe('Detalle de guía: solo lectura con sesión', () => {
  let mock: HttpTestingController;
  let cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Autenticado', username: 'prueba', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.setAttribute('open', ''); } });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', { configurable: true, value: function(this: HTMLDialogElement) { this.removeAttribute('open'); this.dispatchEvent(new Event('close')); } });
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre,
        limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({}) } },
    ] }); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => mock.verify());
  const req = (url: string) => mock.expectOne(r => r.url === url);
  const abrir = (id: string | number = 11) => RouterTestingHarness.create(`/app/guias/${id}`);
  const instancia = (h: RouterTestingHarness): DetalleGuia => h.fixture.debugElement.query(By.directive(DetalleGuia)).componentInstance;
  function asociados(id = 11, clienteId = 1, pagos = [cobro(id, clienteId)]) {
    req(`/api/clientes/${clienteId}`).flush(cliente(clienteId));
    req(`/api/clientes/${clienteId}/credito`).flush({ ...pagina([]), clienteId, creditoDisponibleTotal: 50 });
    req(`/api/clientes/${clienteId}/cobranzas`).flush(pagina(pagos));
    if (usuario()?.rol !== 'VENDEDOR') req(`/api/admin/clientes/${clienteId}/movimientos-guias`).flush(historial(id, clienteId));
  }
  it.each<Rol>(['ADMINISTRADOR', 'LECTOR', 'VENDEDOR'])('%s accede por ID con cookies y consultas permitidas', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir();
    const r = req('/api/guias/11'); expect(r.request.method).toBe('GET'); expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false); r.flush(guia());
    if (rol === 'VENDEDOR') mock.expectNone(r => r.url.startsWith('/api/admin/'));
    asociados(); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('Guía 000012');
    expect(h.routeNativeElement?.querySelectorAll('input,form').length).toBe(0);
  });
  it('mantiene resumen compacto, ceros, PEN y crédito del cliente separado de la guía', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); asociados(); h.detectChanges(); const host = h.routeNativeElement!;
    expect(host.querySelectorAll('h1').length).toBe(1); expect(host.querySelector('h1')?.textContent).toBe('Detalle de guía');
    const cards = host.querySelectorAll('.resumen article'); expect(cards[0].textContent).toContain('200.00'); expect(cards[1].textContent).toContain('120.00'); expect(cards[2].textContent).toContain('50.00');
    expect(host.querySelector('.resumen')?.textContent).not.toContain('80.00'); expect(host.querySelector('.identidad')?.textContent).toContain('25/11/2026');
  });
  it('muestra el saldo de apertura por separado cuando el original se desconoce', async () => {
    const h = await abrir();
    const dto = { ...guia(), origen: 'HISTORICA', vendedorId: null, cantidadDocenas: null,
      importeInicial: null, saldoInicial: 600, aperturaHistorica: { fechaCorte: '2026-11-01', pagoPrevioDocumentado: null } };
    req('/api/guias/11').flush(JSON.stringify(dto).replace('"saldoInicial":600', '"saldoInicial":99999999999999999.99'));
    asociados(11, 1, []); h.detectChanges();
    const identidad = h.routeNativeElement?.querySelector('.datos')?.textContent;
    expect(identidad).toContain('Importe original documentado');
    expect(identidad).toContain('No documentado');
    expect(identidad).toContain('99,999,999,999,999,999.99');
    expect(identidad).toContain('2026-11-01');
  });
  it('abre desde Guías y regresa conservando número sin cachear importes', async () => {
    TestBed.inject(GuiasService).recordar({ modo: 'numero', numero: '000012', clienteId: null, page: 0 });
    const h = await RouterTestingHarness.create('/app/guias'); req('/api/guias').flush(guia()); req('/api/clientes/1').flush(cliente()); h.detectChanges();
    h.routeNativeElement!.querySelector<HTMLAnchorElement>('app-guias tbody td:first-child a')!.click(); await h.fixture.whenStable();
    req('/api/guias/11').flush(guia()); asociados(); h.detectChanges(); expect(TestBed.inject(Router).url).toBe('/app/guias/11');
    h.routeNativeElement!.querySelector<HTMLAnchorElement>('app-guia-detalle a')!.click(); await h.fixture.whenStable(); req('/api/guias').flush(guia()); req('/api/clientes/1').flush(cliente());
  });
  it('abre una guía desde la ficha de cliente usando el ID real', async () => {
    const h = await RouterTestingHarness.create('/app/clientes/1'); req('/api/clientes/1').flush(cliente());
    req('/api/clientes/1/estado-cuenta').flush({ cliente: { id: 1 }, deudaPendienteTotal: 120, creditoDisponible: 50, cantidadGuiasPendientes: 1, importeVigenteTotal: 200, totalAplicado: 80, ultimoPago: null });
    req('/api/clientes/1/guias').flush(pagina([guia()])); h.detectChanges(); h.routeNativeElement!.querySelector<HTMLAnchorElement>('.tabla a')!.click(); await h.fixture.whenStable();
    req('/api/guias/11').flush(guia()); asociados(); expect(TestBed.inject(Router).url).toBe('/app/guias/11');
  });
  it('filtra aplicaciones por guía dentro de la página y no convierte aplicaciones en ingresos', async () => {
    const h = await abrir(); req('/api/guias/11').flush({ ...guia(), saldoPendiente: 80 });
    const c = cobro(); c.pago.monto = 170; c.pago.aplicaciones[0].importeAplicado = 120; c.pago.aplicaciones[0].importeNeto = 120;
    c.pago.aplicaciones.push({ ...c.pago.aplicaciones[0], aplicacionId: 99, guiaId: 12, numeroGuia: '999999', importeAplicado: 50, importeNeto: 50 }); asociados(11, 1, [c]); h.detectChanges();
    const host = h.routeNativeElement!; expect(host.querySelectorAll('.cobranza').length).toBe(1); expect(host.querySelector('.cobranza')?.textContent).toContain('170.00');
    expect(host.querySelector('.cobranza table')?.textContent).toContain('120.00'); expect(host.querySelector('.cobranza table')?.textContent).not.toContain('50.00'); expect(host.querySelector('.cobranza table')?.textContent).not.toContain('999999');
  });
  it('dos cobranzas reales se muestran como dos ingresos de origen con sus aplicaciones', async () => {
    const h = await abrir(); req('/api/guias/11').flush({ ...guia(), importeVigente: 300, saldoPendiente: 0 });
    const a = cobro(), b = cobro(); a.pago.monto = 100; a.pago.aplicaciones[0].importeAplicado = 100; a.pago.aplicaciones[0].importeNeto = 100;
    b.cobranzaId = 18; b.pago = { ...b.pago, pagoId: 19, codigoPago: 'SEGUNDO', monto: 200, metodoPago: 'YAPE', aplicaciones: [{ ...b.pago.aplicaciones[0], aplicacionId: 16, importeAplicado: 200, importeNeto: 200 }] };
    asociados(11, 1, [a, b]); h.detectChanges(); const host = h.routeNativeElement!; expect(host.querySelectorAll('.cobranza').length).toBe(2); expect(host.textContent).toContain('Efectivo'); expect(host.textContent).toContain('Yape');
  });
  it('pago 170 y aplicación 120 no atribuyen el crédito 50 del cliente a la guía', async () => {
    const h = await abrir(); req('/api/guias/11').flush({ ...guia(), importeVigente: 120, saldoPendiente: 0 });
    const c = cobro(); c.pago.monto = 170; c.pago.metodoPago = 'TRANSFERENCIA_BCP'; c.pago.aplicaciones[0].importeAplicado = 120; c.pago.aplicaciones[0].importeNeto = 120; asociados(11, 1, [c]); h.detectChanges();
    const host = h.routeNativeElement!; expect(host.querySelector('.cobranza p')?.textContent).toContain('170.00'); expect(host.querySelector('.cobranza table')?.textContent).toContain('120.00');
    expect(host.querySelector('.cobranza table')?.textContent).not.toContain('170.00'); expect(host.querySelector('.resumen article:last-child')?.textContent).toContain('50.00');
  });
  it('muestra reversión y compensaciones expuestas sin inventar estado de aplicación', async () => {
    const h = await abrir(); req('/api/guias/11').flush({ ...guia(), saldoPendiente: 200 }); const c = cobro(); c.pago.estado = 'REVERTIDO';
    c.pago.reversion = { reversionId: 20, motivo: 'Prueba controlada', actorNombre: 'Actor de reversión', fechaEfectiva: '2026-11-26', registradoEn: '2026-11-27T01:00:00Z' };
    c.pago.aplicaciones[0].importeNeto = 0; c.pago.aplicaciones[0].compensaciones = [{ compensacionId: 30, importe: 80, fechaEfectiva: '2026-11-26', registradoEn: '2026-11-27T01:00:00Z' }]; asociados(11, 1, [c]); h.detectChanges();
    const host = h.routeNativeElement!; expect(host.textContent).toContain('Pago revertido'); expect(host.textContent).toContain('Actor de reversión'); expect(host.textContent).toContain('Compensación de esta aplicación'); expect(host.querySelector('.cobranza table')?.textContent).toContain('S/ 0.00');
  });
  it('historial de ajustes usa actor y fechas reales de respuesta, sin reconstruir auditoría general', async () => {
    const h = await abrir(); req('/api/guias/11').flush({ ...guia(), estado: 'ANULADA', importeVigente: 0, saldoPendiente: 0, fechaAnulacion: '2026-11-26', operacionAnulacionId: 4 });
    req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/credito').flush({ clienteId: 1, creditoDisponibleTotal: 0 }); req('/api/clientes/1/cobranzas').flush(pagina([]));
    const hst = historial(); hst.movimientos.contenido = ['INICIAL', 'CORRECCION_CARGO', 'CORRECCION_ABONO', 'ANULACION'].map((tipo, i) => ({ ...hst.movimientos.contenido[0], ajusteId: i+1, operacionId: i+1, tipo, monto: [200,50,10,240][i], variacionObligacion: [200,50,-10,-240][i], fechaEfectiva: '2026-11-26', motivo: 'Motivo de respuesta' }));
    req('/api/admin/clientes/1/movimientos-guias').flush(hst); h.detectChanges(); const tabla = h.routeNativeElement!.querySelector('[aria-label="Historial de ajustes"]')!;
    expect(tabla.textContent).toContain('Actor de respuesta'); expect(tabla.textContent).toContain('26/11/2026'); expect(tabla.textContent).toContain('25/11/2026 21:00'); expect(tabla.textContent).toContain('Corrección de abono'); expect(tabla.textContent).not.toContain('Autenticado');
  });
  it('VENDEDOR no puede invocar el historial administrativo ni directamente desde el servicio', async () => {
    usuario.update(u => u ? { ...u, rol: 'VENDEDOR' } : null); const h = await abrir(); req('/api/guias/11').flush(guia()); asociados();
    let status = 0; TestBed.inject(GuiasService).historial(1, 11, 0).subscribe({ error: e => status = e.status }); expect(status).toBe(403); mock.expectNone(r => r.url.startsWith('/api/admin/')); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('pero no el historial');
  });
  it('página vacía de aplicaciones no se presenta como ausencia global y permite seguir', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/credito').flush({ clienteId: 1, creditoDisponibleTotal: 0 }); req('/api/admin/clientes/1/movimientos-guias').flush(historial());
    req('/api/clientes/1/cobranzas').flush(pagina([cobro(12)], 0, true)); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('en esta página de cobranzas'); mock.expectNone('/api/clientes/1/cobranzas');
    instancia(h).pagina('aplicaciones', 1); const r = req('/api/clientes/1/cobranzas'); expect(r.request.params.get('page')).toBe('1'); r.flush(pagina([cobro()], 1));
    expect(instancia(h).aplicaciones().dato?.contenido.length).toBe(1); instancia(h).pagina('aplicaciones', 1); mock.expectNone('/api/clientes/1/cobranzas');
  });
  it('historial filtra por ID de guía y pagina solo esa sección', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/credito').flush({ clienteId: 1, creditoDisponibleTotal: 0 }); req('/api/clientes/1/cobranzas').flush(pagina([]));
    const r = req('/api/admin/clientes/1/movimientos-guias'); expect(r.request.params.get('guiaId')).toBe('11'); expect(r.request.params.get('size')).toBe('20'); r.flush(historial(11, 1, 0, true));
    instancia(h).pagina('historial', 1); const siguiente = req('/api/admin/clientes/1/movimientos-guias'); expect(siguiente.request.params.get('page')).toBe('1'); siguiente.flush(historial(11, 1, 1)); mock.expectNone('/api/clientes/1/cobranzas');
  });
  it.each([0, 401, 403, 404, 500])('maneja HTTP %s de guía sin datos financieros ficticios', async status => {
    const h = await abrir(); const f = instancia(h); const r = req('/api/guias/11');
    if (status === 0) r.error(new ProgressEvent('error')); else r.flush({ mensaje: 'privado-no-mostrar' }, { status, statusText: 'Error' });
    if (status === 401) await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login'));
    else { h.detectChanges(); expect(h.routeNativeElement?.textContent).not.toContain('privado-no-mostrar'); expect(h.routeNativeElement?.querySelector('.resumen')).toBeNull(); expect(f.guia().error).not.toBe(''); }
    mock.expectNone(r => r.url.startsWith('/api/clientes/'));
    if (status === 0 || status === 500) { f.cargar('guia'); req('/api/guias/11').flush(guia()); asociados(); }
  });
  it('errores de aplicaciones o historial no bloquean el resumen; reintento es por sección', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/credito').flush({ clienteId: 1, creditoDisponibleTotal: 50 });
    req('/api/clientes/1/cobranzas').flush({}, { status: 503, statusText: 'Unavailable' }); req('/api/admin/clientes/1/movimientos-guias').flush({}, { status: 403, statusText: 'Forbidden' }); h.detectChanges();
    expect(h.routeNativeElement?.querySelector('.resumen')?.textContent).toContain('120.00'); instancia(h).cargar('aplicaciones'); req('/api/clientes/1/cobranzas').flush(pagina([])); mock.expectNone('/api/guias/11');
  });
  it('datos vacíos se distinguen de cargas y no inventan historial', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/credito').flush({ clienteId: 1, creditoDisponibleTotal: 0 }); req('/api/clientes/1/cobranzas').flush(pagina([]));
    const hst = historial(); hst.movimientos.contenido = []; hst.movimientos.totalElementos = 0; hst.movimientos.totalPaginas = 0; req('/api/admin/clientes/1/movimientos-guias').flush(hst); h.detectChanges();
    expect(h.routeNativeElement?.textContent).toContain('No se encontraron aplicaciones'); expect(h.routeNativeElement?.textContent).toContain('No hay ajustes');
  });
  it('Actualización en curso no duplica consultas', async () => {
    const h = await abrir(); const f = instancia(h); const r = req('/api/guias/11'); f.actualizar(); mock.expectNone('/api/guias/11'); r.flush(guia()); asociados();
    f.actualizar(); f.actualizar(); req('/api/guias/11').flush(guia()); asociados();
  });
  it('cambio rápido de guía cancela respuesta y secciones anteriores', async () => {
    const h = await abrir(); const anterior = req('/api/guias/11'); await h.navigateByUrl('/app/guias/12'); expect(anterior.cancelled).toBe(true); expect(() => anterior.flush(guia())).toThrow();
    req('/api/guias/12').flush(guia(12, '000013', 2)); const pendientes = mock.match(r => r.url.includes('/clientes/2'));
    await h.navigateByUrl('/app/guias/13'); expect(pendientes.every(r => r.cancelled)).toBe(true); req('/api/guias/13').flush(guia(13, '000014', 3)); asociados(13, 3); expect(instancia(h).guia().dato?.numeroGuia).toBe('000014');
  });
  it('logout limpia todas las secciones y cancela peticiones; no se recuperan respuestas tardías', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); const pendientes = mock.match(r => r.url.includes('/clientes/1')); usuario.set(null); cierre.next();
    expect(pendientes.every(r => r.cancelled)).toBe(true); const f = instancia(h); expect(f.id()).toBeNull(); expect(f.guia().dato).toBeNull(); expect(f.credito().dato).toBeNull(); expect(f.aplicaciones().dato).toBeNull(); expect(f.historial().dato).toBeNull();
  });
  it('salir cancela lecturas de secciones pendientes', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia()); const pendientes = mock.match(r => r.url.includes('/clientes/1')); h.fixture.destroy(); expect(pendientes.every(r => r.cancelled)).toBe(true);
  });
  it.each(['abc', '0', '-1', '2147483648'])('ID inválido %s no solicita endpoints', async id => {
    const h = await abrir(id); expect(instancia(h).aviso()).toContain('no es válido'); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('rechaza guía de otro ID y movimientos de otra guía', async () => {
    const h = await abrir(); req('/api/guias/11').flush(guia(12)); expect(instancia(h).guia().dato).toBeNull();
    instancia(h).cargar('guia'); req('/api/guias/11').flush(guia()); req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/credito').flush({ clienteId: 1, creditoDisponibleTotal: 0 }); req('/api/clientes/1/cobranzas').flush(pagina([]));
    req('/api/admin/clientes/1/movimientos-guias').flush(historial(12)); expect(instancia(h).historial().dato).toBeNull(); expect(instancia(h).historial().error).not.toBe('');
  });
});
