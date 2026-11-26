import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Rol, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { ClientesService } from './clientes.service';
import { Clientes } from './clientes';
import { FichaCliente } from './ficha-cliente';
import { ClienteDetalle, EstadoCuenta, GuiaCliente, CobranzaCliente, Pagina, FuenteCredito } from './ficha-cliente.model';

const cliente = (id = 1): ClienteDetalle => ({ id, nombre: `Cliente de prueba ${id}`, documento: '00123456',
  activo: true, telefono: '999000111', direccion: 'Dirección de prueba', version: 0, creadoEn: '2026-11-25T03:00:00Z', actualizadoEn: null });
const cuenta = (id = 1): EstadoCuenta => ({ cliente: { id, nombre: cliente(id).nombre }, deudaPendienteTotal: 100,
  creditoDisponible: 50, cantidadGuiasPendientes: 1, importeVigenteTotal: 180, totalAplicado: 80,
  ultimoPago: { pagoId: 9, codigoPago: 'PAGO-9', cobranzaId: 8, monto: 80, metodoPago: 'YAPE', fechaPago: '2026-11-25', operacionId: 7, registradoEn: '2026-11-25T18:00:00Z' } });
const guia = (id = 1): GuiaCliente => ({ id: 11, clienteId: id, numeroGuia: '000012', fechaEntrega: '2026-11-25', importeVigente: 180, saldoPendiente: 100, estado: 'VIGENTE' });
const pagina = <T>(content: T[], page = 0, hasNext = false): Pagina<T> => ({ content, page, size: 20, hasNext });
const pago = (id = 1): CobranzaCliente => ({ cobranzaId: 8, cliente: { id, nombre: cliente(id).nombre }, responsable: { id: 1, nombre: 'Responsable de prueba' }, registradoEn: '2026-11-25T18:00:00Z',
  pago: { pagoId: 9, codigoPago: 'PAGO-9', monto: 80, metodoPago: 'YAPE', fechaPago: '2026-11-25', estado: 'VIGENTE', reversion: null,
    aplicaciones: [{ aplicacionId: 6, guiaId: 11, numeroGuia: '000012', importeAplicado: 80, fechaAplicacion: '2026-11-25', operacionId: 7, origen: 'POSTERIOR', tipoOperacion: 'APLICAR_CREDITO', importeNeto: 60,
      compensaciones: [{ compensacionId: 5, fechaEfectiva: '2026-11-25', importe: 20 }] }] } });
const fuente: FuenteCredito = { pagoId: 10, codigoPago: 'PAGO-10', cobranzaId: 12, fechaPago: '2026-11-25', montoOriginal: 150, aplicadoNeto: 100, disponible: 50 };

describe('Ficha de cliente: lectura con sesión', () => {
  let mock: HttpTestingController;
  const usuario = signal<Usuario | null>(null);
  let cierre: Subject<void>;
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'prueba', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.setAttribute('open', ''); } });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', { configurable: true, value: function(this: HTMLDialogElement) { this.removeAttribute('open'); this.dispatchEvent(new Event('close')); } });
    TestBed.configureTestingModule({ providers: [provideRouter(routes),
      provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()),
        alCerrar: cierre, limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({}) } },
    ] });
    mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => mock.verify());
  const req = (sufijo = '', id = 1) => mock.expectOne(r => r.url === `/api/clientes/${id}${sufijo}`);
  const abrir = (id: number | string = 1) => RouterTestingHarness.create(`/app/clientes/${id}`);
  const instancia = (h: RouterTestingHarness): FichaCliente => h.fixture.debugElement.query(By.directive(FichaCliente)).componentInstance;
  const basicas = (id = 1) => { req('', id).flush(cliente(id)); req('/estado-cuenta', id).flush(cuenta(id)); req('/guias', id).flush(pagina([guia(id)])); };
  const sinCredito = (id = 1) => {
    req('/credito', id).flush({ ...pagina([]), clienteId: id, creditoDisponibleTotal: 0 });
    req('/credito/movimientos', id).flush({ ...pagina([]), clienteId: id });
  };

  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'])('consulta con %s usando cookies y solo tres GET iniciales', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir();
    const solicitudes = mock.match(r => r.url.startsWith('/api/'));
    expect(solicitudes.length).toBe(3);
    for (const r of solicitudes) {
      expect(r.request.method).toBe('GET'); expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false);
      r.flush(r.request.url.endsWith('/guias') ? pagina([guia()]) : r.request.url.endsWith('/estado-cuenta') ? cuenta() : cliente());
    }
    h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain(cliente().nombre);
    mock.expectNone(r => r.url.includes('/admin/'));
  });
  it('identifica al cliente, conserva ceros y muestra deuda y crédito sin compensarlos', async () => {
    const h = await abrir(); basicas(); h.detectChanges(); const host = h.routeNativeElement!;
    expect(host.querySelectorAll('h1').length).toBe(1); expect(host.querySelector('h1')?.textContent).toBe('Ficha de cliente');
    expect(host.textContent).toContain('00123456'); expect(host.textContent).toContain('000012');
    const tarjetas = host.querySelectorAll('.resumen article'); expect(tarjetas[0].textContent).toContain('100.00'); expect(tarjetas[1].textContent).toContain('50.00');
    expect(host.querySelector('.tabla a')?.getAttribute('href')).toBe('/app/guias/11'); expect(host.querySelectorAll('input,form').length).toBe(0);
  });
  it('cada sección termina independientemente de un resumen lento', async () => {
    const h = await abrir(); req().flush(cliente()); req('/guias').flush(pagina([guia()])); h.detectChanges();
    expect(h.routeNativeElement?.textContent).toContain('000012'); expect(h.routeNativeElement?.textContent).toContain('Cargando resumen');
    req('/estado-cuenta').flush(cuenta());
  });
  it('pestañas bajo demanda reutilizan respuestas y no duplican solicitudes en curso', async () => {
    const h = await abrir(); basicas(); const f = instancia(h);
    f.seleccionar('pagos'); f.seleccionar('pagos'); req('/cobranzas').flush(pagina([pago()]));
    f.seleccionar('credito'); f.seleccionar('credito'); sinCredito();
    f.seleccionar('datos'); f.seleccionar('guias'); f.seleccionar('pagos'); f.seleccionar('credito');
    mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('presenta pago, aplicaciones, compensaciones y reversión sin sumar ingresos', async () => {
    const h = await abrir(); basicas(); instancia(h).seleccionar('pagos');
    const cobro = pago(); cobro.pago.estado = 'REVERTIDO'; cobro.pago.reversion = { reversionId: 15, actorNombre: 'Administrador', motivo: 'Prueba de reversión', fechaEfectiva: '2026-11-26' };
    req('/cobranzas').flush(pagina([cobro])); h.detectChanges(); const host = h.routeNativeElement!;
    expect(host.querySelectorAll('.pago').length).toBe(1); expect(host.textContent).toContain('REVERTIDO');
    expect(host.textContent).toContain('Aplicaciones a guías (1)'); expect(host.textContent).toContain('60.00'); expect(host.textContent).toContain('Compensación');
    expect(host.textContent).not.toContain('160.00'); expect(host.textContent).toContain('APLICAR_CREDITO');
  });
  it('presenta fuentes y eventos originales de crédito sin calcular deltas', async () => {
    const h = await abrir(); basicas(); instancia(h).seleccionar('credito');
    req('/credito').flush({ ...pagina([fuente]), clienteId: 1, creditoDisponibleTotal: 50 });
    req('/credito/movimientos').flush({ ...pagina([{ tipo: 'INGRESO_PAGO', referenciaId: 10, codigoPago: 'PAGO-10', tipoOperacion: 'REGISTRAR_COBRANZA', fechaEfectiva: '2026-11-25', guiaId: null, importe: 150 },
      { tipo: 'APLICACION_PAGO', referenciaId: 11, codigoPago: 'PAGO-10', tipoOperacion: 'APLICAR_CREDITO', fechaEfectiva: '2026-11-25', guiaId: 11, importe: 100 }]), clienteId: 1 });
    h.detectChanges(); const texto = h.routeNativeElement!.textContent!;
    expect(texto).toContain('no se aplica automáticamente'); expect(texto).toContain('no variaciones del saldo');
    expect(texto).toContain('150.00'); expect(texto).not.toContain('250.00'); expect(texto).toContain('Total disponible:');
  });
  it('fuentes y movimientos de crédito tienen errores y cargas independientes', async () => {
    const h = await abrir(); basicas(); instancia(h).seleccionar('credito');
    req('/credito').flush({ ...pagina([fuente]), clienteId: 1, creditoDisponibleTotal: 50 });
    req('/credito/movimientos').flush({}, { status: 500, statusText: 'Error' }); h.detectChanges();
    expect(h.routeNativeElement?.textContent).toContain('PAGO-10'); expect(instancia(h).movimientos().error).not.toBe('');
    instancia(h).cargar('movimientos', true); req('/credito/movimientos').flush({ ...pagina([]), clienteId: 1 });
    mock.expectNone(r => r.url === '/api/clientes/1/credito');
  });
  it('muestra vacíos reales en las secciones y ausencia de último pago', async () => {
    const h = await abrir(); req().flush(cliente()); req('/estado-cuenta').flush({ ...cuenta(), ultimoPago: null }); req('/guias').flush(pagina([]));
    h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('Sin pagos vigentes'); expect(h.routeNativeElement?.textContent).toContain('No hay guías');
    const f = instancia(h); f.seleccionar('pagos'); req('/cobranzas').flush(pagina([])); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('No hay pagos');
    f.seleccionar('credito'); sinCredito(); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('No hay movimientos');
  });
  it('Datos reutiliza información administrativa y admite campos ausentes', async () => {
    const h = await abrir(); req().flush({ ...cliente(), documento: null, telefono: null, direccion: null, activo: false }); req('/estado-cuenta').flush(cuenta()); req('/guias').flush(pagina([]));
    instancia(h).seleccionar('datos'); h.detectChanges(); const texto = h.routeNativeElement!.textContent!;
    expect(texto).toContain('Inactivo'); expect(texto).toContain('No registrada'); expect(texto).toContain('Sin actualizaciones');
    mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it.each([0, 403, 404, 500])('maneja error HTTP %s sin exponer cuerpo ni sustituir importes por cero', async status => {
    const h = await abrir(); req().flush(cliente()); req('/guias').flush(pagina([])); const r = req('/estado-cuenta');
    if (status === 0) r.error(new ProgressEvent('error')); else r.flush({ secreto: 'no-exponer' }, { status, statusText: 'Error' });
    h.detectChanges(); const host = h.routeNativeElement!; expect(host.textContent).not.toContain('no-exponer'); expect(host.querySelector('.resumen')).toBeNull();
    expect(instancia(h).cuenta().codigo).toBe(status);
    if (status === 0 || status === 500) { instancia(h).cargar('cuenta', true); req('/estado-cuenta').flush(cuenta()); }
    else expect(host.textContent).not.toContain('Reintentar resumen');
  });
  it('Actualizar ficha renueva solo las secciones previamente consultadas', async () => {
    const h = await abrir(); basicas(); instancia(h).actualizar(); basicas();
    mock.expectNone(r => r.url.endsWith('/cobranzas') || r.url.includes('/credito'));
  });
  it('paginación de guías respeta hasNext y no inventa totales', async () => {
    const h = await abrir(); req().flush(cliente()); req('/estado-cuenta').flush(cuenta()); req('/guias').flush(pagina([guia()], 0, true));
    const f = instancia(h); f.pagina('guias', 1); const r = req('/guias'); expect(r.request.params.get('page')).toBe('1'); expect(r.request.params.get('size')).toBe('20'); r.flush(pagina([], 1));
    f.pagina('guias', 1); mock.expectNone(r => r.url.endsWith('/guias')); f.pagina('guias', -1); req('/guias').flush(pagina([guia()]));
  });
  it.each(['pagos', 'credito', 'movimientos'] as const)('pagina %s de forma independiente con el contrato real', async seccion => {
    const h = await abrir(); basicas(); const f = instancia(h);
    if (seccion === 'pagos') {
      f.seleccionar('pagos'); req('/cobranzas').flush(pagina([pago()], 0, true));
    } else {
      f.seleccionar('credito');
      req('/credito').flush({ ...pagina([fuente], 0, seccion === 'credito'), clienteId: 1, creditoDisponibleTotal: 50 });
      req('/credito/movimientos').flush({ ...pagina([], 0, seccion === 'movimientos'), clienteId: 1 });
    }
    f.pagina(seccion, 1);
    const sufijo = seccion === 'pagos' ? '/cobranzas' : seccion === 'credito' ? '/credito' : '/credito/movimientos';
    const r = req(sufijo); expect(r.request.params.get('page')).toBe('1');
    r.flush({ ...pagina([], 1), clienteId: 1, creditoDisponibleTotal: 50 });
    f.pagina(seccion, 1); mock.expectNone(r => r.url.endsWith(sufijo));
    for (const otra of ['guias', 'pagos', 'credito', 'movimientos'] as const) {
      expect(f.paginas[otra]).toBe(otra === seccion ? 1 : 0);
    }
  });
  it('navega pestañas con teclado y conserva el panel y foco accesibles', async () => {
    const h = await abrir(); basicas(); h.detectChanges();
    const tab = h.routeNativeElement!.querySelector<HTMLButtonElement>('#tab-guias')!;
    tab.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true })); req('/cobranzas').flush(pagina([])); h.detectChanges();
    expect(instancia(h).pestana()).toBe('pagos'); expect(h.routeNativeElement?.querySelector('#tab-pagos')?.getAttribute('aria-selected')).toBe('true');
    expect(h.routeNativeElement?.querySelector('[role=tabpanel]')?.getAttribute('aria-labelledby')).toBe('tab-pagos');
  });
  it('abre desde el listado y restaura sus filtros y página al volver sin almacenar filas', async () => {
    const api = TestBed.inject(ClientesService); api.recordarConsulta({ page: 2, size: 50, nombre: 'prueba', dni: '00123456' });
    const h = await RouterTestingHarness.create('/app/clientes'); mock.expectOne(r => r.url === '/api/clientes').flush([cliente()]); h.detectChanges();
    h.routeNativeElement!.querySelector<HTMLAnchorElement>('tbody a')!.click(); await h.fixture.whenStable(); basicas(); h.detectChanges();
    expect(TestBed.inject(Router).url).toBe('/app/clientes/1');
    h.routeNativeElement!.querySelector<HTMLAnchorElement>('app-ficha-cliente a')!.click(); await h.fixture.whenStable();
    const r = mock.expectOne(r => r.url === '/api/clientes'); expect(r.request.params.get('page')).toBe('2'); expect(r.request.params.get('nombre')).toBe('prueba'); r.flush([cliente()]);
    const listado = h.fixture.debugElement.query(By.directive(Clientes)).componentInstance as Clientes;
    expect(listado.documento).toBe('00123456'); expect(listado.tamano).toBe(50);
  });
  it('cambio rápido de cliente cancela respuestas anteriores y limpia pestañas y páginas', async () => {
    const h = await abrir(); const viejas = mock.match(r => r.url.startsWith('/api/clientes/1'));
    await h.navigateByUrl('/app/clientes/2'); expect(viejas.every(r => r.cancelled)).toBe(true); expect(() => viejas[0].flush(cliente())).toThrow();
    basicas(2); h.detectChanges(); expect(instancia(h).datos().dato?.id).toBe(2); expect(h.routeNativeElement?.textContent).not.toContain('Cliente de prueba 1');
  });
  it('cambiar de cliente borra datos ya cargados, incluso de las pestañas inactivas', async () => {
    const h = await abrir(); basicas(); const f = instancia(h); f.seleccionar('pagos'); req('/cobranzas').flush(pagina([pago()]));
    await h.navigateByUrl('/app/clientes/2'); expect(f.pagos().dato).toBeNull(); expect(f.pestana()).toBe('guias'); basicas(2);
  });
  it('401 elimina toda la ficha y redirige a Login mediante el interceptor existente', async () => {
    const h = await abrir(); const f = instancia(h); const pendientes = [req(), req('/guias')];
    req('/estado-cuenta').flush({}, { status: 401, statusText: 'Unauthorized' });
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login'));
    expect(f.id()).toBeNull(); expect(f.cuenta().dato).toBeNull(); expect(usuario()).toBeNull();
    expect(pendientes.every(r => r.cancelled)).toBe(true);
  });
  it('logout u otra pestaña borra secciones, filtros guardados y cancela solicitudes', async () => {
    const h = await abrir(); basicas(); const f = instancia(h);
    TestBed.inject(ClientesService).recordarConsulta({ page: 2, size: 50, nombre: 'privado', dni: '00123456' });
    f.seleccionar('pagos'); req('/cobranzas').flush(pagina([pago()])); f.seleccionar('credito');
    const pendientes = [req('/credito'), req('/credito/movimientos')]; usuario.set(null); cierre.next();
    expect(pendientes.every(r => r.cancelled)).toBe(true); expect(f.datos().dato).toBeNull(); expect(f.cuenta().dato).toBeNull();
    expect(f.pagos().dato).toBeNull(); expect(f.guias().dato).toBeNull();
    expect(TestBed.inject(ClientesService).recuperarConsulta()).toEqual({ page: 0, size: 20, nombre: '', dni: '' });
    h.detectChanges(); expect(h.routeNativeElement?.querySelector('.resumen')).toBeNull();
  });
  it('salir de la ficha cancela todas las consultas pendientes', async () => {
    const h = await abrir(); const pendientes = mock.match(r => r.url.startsWith('/api/clientes/1')); h.fixture.destroy(); expect(pendientes.every(r => r.cancelled)).toBe(true);
  });
  it.each(['abc', '-1', '0', '2147483648'])('rechaza identificador %s sin enviar solicitudes', async id => {
    const h = await abrir(id); expect(instancia(h).aviso()).toContain('no es válido'); mock.expectNone(r => r.url.startsWith('/api/clientes/'));
  });
  it('rechaza respuesta de otra identidad sin mostrar sus datos', async () => {
    const h = await abrir(); req().flush(cliente(2)); req('/estado-cuenta').flush(cuenta()); req('/guias').flush(pagina([])); h.detectChanges();
    expect(instancia(h).datos().error).not.toBe(''); expect(h.routeNativeElement?.textContent).not.toContain('Cliente de prueba 2');
  });
});
