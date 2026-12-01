import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AutenticacionService, Rol } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { routes } from '../app.routes';
import { Inicio } from './inicio';
import { InicioService } from './inicio.service';
import { fechaLima, rangoPeriodo, rangoValido } from './periodo';

const resumen = {
  periodo: { desde: '2026-11-01', hasta: '2026-11-25' },
  ventasPorEntrega: { importeVigenteActual: 120, cantidadGuiasEntregadas: 2 },
  cobranzasPeriodo: { neto: -25 }, saldosActuales: { deudaTotal: 500, clientesConDeuda: 3 },
  consultadoEn: '2026-11-25T15:30:00Z', zonaNegocio: 'America/Lima',
};
describe('Fechas del panel', () => {
  it('usa Lima aunque UTC ya sea el día siguiente y cruza mes/año', () => {
    const ahora = new Date('2027-01-01T03:00:00Z');
    expect(fechaLima(ahora)).toBe('2026-12-31');
    expect(rangoPeriodo('hoy', ahora)).toEqual({ desde: '2026-12-31', hasta: '2026-12-31' });
    expect(rangoPeriodo('ayer', new Date('2027-01-01T12:00:00Z'))).toEqual({ desde: '2026-12-31', hasta: '2026-12-31' });
    expect(rangoPeriodo('semana', ahora)).toEqual({ desde: '2026-12-25', hasta: '2026-12-31' });
    expect(rangoPeriodo('mes', ahora)).toEqual({ desde: '2026-12-01', hasta: '2026-12-31' });
  });
  it('rechaza rangos invertidos, fechas inexistentes y permite un solo día', () => {
    expect(rangoValido({ desde: '2026-02-30', hasta: '2026-03-01' })).toBe(false);
    expect(rangoValido({ desde: '2026-12-02', hasta: '2026-12-01' })).toBe(false);
    expect(rangoValido({ desde: '', hasta: '' })).toBe(false);
    expect(rangoValido({ desde: '2026-11-25', hasta: '2026-11-25' })).toBe(true);
  });
});
describe('Inicio integrado con autenticación real y HTTP simulado', () => {
  let mock: HttpTestingController;
  let auth: AutenticacionService;
  beforeEach(() => {
    // Un día distinto del primero evita que Hoy y Este mes sean el mismo rango.
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-11-25T15:30:00Z'));
    // jsdom no implementa el comportamiento nativo de dialog de Chrome.
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.setAttribute('open', ''); } });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', { configurable: true, value: function(this: HTMLDialogElement) { this.removeAttribute('open'); this.dispatchEvent(new Event('close')); } });
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting()] });
    mock = TestBed.inject(HttpTestingController); auth = TestBed.inject(AutenticacionService);
  });
  afterEach(() => {
    try { mock.expectNone(r => r.url.endsWith('/cobranzas')); mock.verify(); }
    finally { vi.restoreAllMocks(); vi.useRealTimers(); }
  });
  function entrar(rol: Rol) {
    auth.ingresar('prueba', 'clave-prueba').subscribe();
    mock.expectOne('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'csrf-prelogin' });
    mock.expectOne('/api/auth/login').flush(null, { status: 204, statusText: 'No Content' });
    mock.expectOne('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'csrf-prueba' });
    mock.expectOne('/api/auth/me').flush({ id: 1, nombre: 'Persona de prueba', username: 'prueba', rol, activo: true });
  }
  function responder(incluirDeudores = true) {
    mock.expectOne(r => r.url.endsWith('/resumen')).flush(resumen);
    if (incluirDeudores) {
    const deudas = mock.expectOne(r => r.url.endsWith('/deudores'));
    expect(deudas.request.params.get('orden')).toBe('DEUDA');
    expect(deudas.request.params.get('size')).toBe('5');
    deudas.flush({ totales: { tramos: [{ tramo: 'DIAS_0_30', importePendiente: 500, cantidadGuiasPendientes: 2 }] }, clientes: { contenido: [] } });
    }
  }
  it.each<Rol>(['ADMINISTRADOR', 'LECTOR'])('muestra las cuatro tarjetas con datos del servidor para %s', rol => {
    entrar(rol); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Cargando resumen');
    responder(); fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.tarjetas article').length).toBe(4);
    expect(fixture.nativeElement.textContent).toContain('120.00');
    expect(fixture.nativeElement.textContent).toContain('-S/ 25.00');
    expect(fixture.nativeElement.textContent).toContain('500.00');
    expect(fixture.nativeElement.textContent).toContain('Clientes con mayor deuda');
    expect(fixture.nativeElement.textContent).not.toContain('Antigüedad de deudas');
    expect(fixture.nativeElement.textContent).not.toContain('Últimos pagos y reversiones');
  });
  it('VENDEDOR navega al Inicio operativo sin solicitar reportes, incluso si invoca el servicio', async () => {
    entrar('VENDEDOR'); const harness = await RouterTestingHarness.create('/app');
    expect(harness.routeNativeElement?.textContent).toContain('Tu espacio de trabajo');
    expect(harness.routeNativeElement?.textContent).not.toContain('Reportes');
    expect(harness.routeNativeElement?.querySelectorAll('nav button[disabled]').length).toBe(0);
    expect(harness.routeNativeElement?.querySelector('nav a[href="/app/cobranzas"]')).not.toBeNull();
    let codigo = 0;
    TestBed.inject(InicioService).resumen(resumen.periodo).subscribe({ error: e => codigo = e.status });
    expect(codigo).toBe(403);
    mock.expectNone(r => r.url.startsWith('/api/admin/'));
    harness.routeNativeElement!.querySelector<HTMLButtonElement>('.menu')!.click(); harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('.menu')!.getAttribute('aria-expanded')).toBe('true');
    harness.routeNativeElement!.querySelector<HTMLButtonElement>('.salir')!.click();
    mock.expectOne('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'csrf-salida' });
    mock.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    await harness.fixture.whenStable();
    expect(auth.estaAutenticado()).toBe(false);
    expect(harness.routeNativeElement?.textContent).toContain('Iniciar sesión');
  });
  it.each<Rol>(['ADMINISTRADOR', 'LECTOR'])('muestra el ranking real recibido, sus enlaces y pagos sin confundir ausencias para %s', rol => {
    entrar(rol); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.ranking').getAttribute('aria-busy')).toBe('true');
    expect(fixture.nativeElement.querySelector('.ranking [role=status]').textContent).toContain('Cargando clientes');
    const nombreLargo = 'Empresa ficticia de nombre extenso para comprobar identificación completa y navegación individual';
    const clientes = [200,120,90,60,30].map((deudaPendienteTotal, i) => ({ clienteId: i + 1, nombre: i === 0 ? nombreLargo : `Empresa ficticia ${i + 1}`, deudaPendienteTotal,
      ...(i === 2 ? {} : { ultimoPagoReal: i === 1 ? null : { fechaPago: '2026-11-04', cantidadPagosEnFecha: 2, cantidadRevertidosEnFecha: i === 3 ? 2 : 0 } }),
    }));
    mock.expectOne(r => r.url.endsWith('/resumen')).flush({ ...resumen, saldosActuales: { deudaTotal: 500, clientesConDeuda: 5 } });
    const solicitud = mock.expectOne(r => r.url.endsWith('/deudores'));
    expect(solicitud.request.params.get('orden')).toBe('DEUDA');
    expect(solicitud.request.params.get('page')).toBe('0');
    expect(solicitud.request.params.get('size')).toBe('5');
    solicitud.flush({ clientes: { contenido: clientes } }); fixture.detectChanges();
    const filas = fixture.nativeElement.querySelectorAll('.clientes-deudores li') as NodeListOf<HTMLElement>;
    expect(filas.length).toBe(5);
    expect(filas[0].querySelector('a')?.textContent).toBe(nombreLargo);
    filas.forEach((fila, i) => {
      expect(fila.querySelector('a')?.getAttribute('href')).toBe(`/app/clientes/${i + 1}`);
      expect(fila.querySelector('.deuda-cliente')?.textContent).toContain(`${clientes[i].deudaPendienteTotal}.00`);
    });
    expect(filas[0].querySelector('time')?.getAttribute('datetime')).toBe('2026-11-04');
    expect(filas[0].querySelector('time')?.textContent).toBe('04/11/2026');
    expect(filas[1].textContent).toContain('Sin pagos registrados');
    expect(filas[2].querySelector('.ultimo-pago')).toBeNull();
    expect(filas[3].textContent).toContain('Reversiones en esa fecha: 2 de 2 pagos.');
    expect(fixture.nativeElement.querySelectorAll('.tarjetas article').length).toBe(4);
  });
  it.each([0, 400, 401, 403, 500, 503])('maneja HTTP %s sin mostrar tarjetas ni exponer cuerpo del error', status => {
    entrar('ADMINISTRADOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    const solicitudes = mock.match(r => r.url.startsWith('/api/admin/'));
    solicitudes.forEach(r => {
      if (r.cancelled) { expect(status).toBe(401); return; }
      status === 0 ? r.error(new ProgressEvent('error')) : r.flush({ detalle: 'secreto-servidor' }, { status, statusText: 'Error' });
    });
    fixture.detectChanges();
    const texto = fixture.nativeElement.textContent;
    expect(texto).not.toContain('secreto-servidor');
    expect(fixture.nativeElement.querySelector('.tarjetas')).toBeNull();
    if (status === 0) expect(texto).toContain('No se pudo conectar');
    if (status === 401) expect(texto).toContain('Iniciar sesión');
    if (status === 403) { expect(texto).toContain('Permisos insuficientes'); expect(texto).not.toContain('Reintentar'); }
    if (![401,403].includes(status)) {
      fixture.nativeElement.querySelector('.estado button').click(); responder(); fixture.detectChanges();
      expect(fixture.nativeElement.querySelectorAll('.tarjetas article').length).toBe(4);
    }
  });
  it('no consulta sin credenciales', () => {
    const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Sesión sin credenciales');
    let status = 0;
    TestBed.inject(InicioService).resumen(resumen.periodo).subscribe({ error: e => status = e.status });
    expect(status).toBe(401); mock.expectNone(r => r.url.startsWith('/api/admin/'));
  });
  it('conserva los cuatro KPI y la cobranza neta negativa si falla el ranking', () => {
    entrar('ADMINISTRADOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    const solicitud = mock.expectOne(r => r.url.endsWith('/resumen'));
    expect(solicitud.request.headers.has('Authorization')).toBe(false);
    expect(solicitud.request.withCredentials).toBe(true);
    expect(solicitud.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    solicitud.flush(resumen);
    mock.expectOne(r => r.url.endsWith('/deudores')).flush({}, { status: 503, statusText: 'Unavailable' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.tarjetas article').length).toBe(4);
    expect(fixture.nativeElement.querySelectorAll('.tarjetas article')[1].textContent).toContain('-S/ 25.00');
    expect(fixture.nativeElement.querySelector('.ranking [role=alert]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.clientes-deudores')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Reintentar consultas');
  });
  it('muestra ceros solamente cuando el servidor confirma un resumen vacío', () => {
    entrar('LECTOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    mock.expectOne(r => r.url.endsWith('/resumen')).flush({ ...resumen,
      ventasPorEntrega: { importeVigenteActual: 0, cantidadGuiasEntregadas: 0 },
      cobranzasPeriodo: { neto: 0 }, saldosActuales: { deudaTotal: 0, clientesConDeuda: 0 },
    });
    mock.expectOne(r => r.url.endsWith('/deudores')).flush({ totales: { tramos: [] }, clientes: { contenido: [] } });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Sin guías entregadas ni cobranza neta');
    expect(fixture.nativeElement.textContent).toContain('No hay clientes con deuda');
    expect(fixture.nativeElement.querySelectorAll('.tarjetas article').length).toBe(4);
  });
  it('cancela peticiones antiguas al cambiar el rango y no consulta rangos inválidos', () => {
    entrar('LECTOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    const anteriores = mock.match(r => r.url.startsWith('/api/admin/'));
    fixture.componentInstance.periodo = 'personalizado';
    fixture.componentInstance.rango = { desde: '2026-11-02', hasta: '2026-11-01' };
    fixture.componentInstance.aplicar(); expect(anteriores.every(r => !r.cancelled)).toBe(true);
    fixture.componentInstance.rango = { desde: '2026-11-01', hasta: '2026-11-02' };
    fixture.componentInstance.aplicar();
    expect(anteriores.filter(r => !r.request.url.endsWith('/deudores')).every(r => r.cancelled)).toBe(true);
    expect(anteriores.find(r => r.request.url.endsWith('/deudores'))!.cancelled).toBe(false);
    const actuales = mock.match(r => r.url.startsWith('/api/admin/'));
    actuales.filter(r => !r.request.url.endsWith('/deudores')).forEach(r => {
      expect(r.request.params.get('desde')).toBe('2026-11-01'); expect(r.request.params.get('hasta')).toBe('2026-11-02');
    });
    auth.limpiar(); expect(actuales.every(r => r.cancelled)).toBe(true);
    expect(anteriores.every(r => r.cancelled)).toBe(true);
    fixture.detectChanges(); expect(fixture.nativeElement.querySelector('.tarjetas')).toBeNull();
  });
  it('LECTOR ve Inicio, Clientes, Guías y Reportes habilitado en la navegación', async () => {
    entrar('LECTOR'); const harness = await RouterTestingHarness.create('/app'); responder(); harness.detectChanges();
    expect(harness.routeNativeElement?.querySelectorAll('nav button[disabled]').length).toBe(0);
    expect(harness.routeNativeElement?.querySelector('nav')?.textContent).toContain('Reportes');
  });
  it('ofrece cinco botones directos, sin selector duplicado, y Fechas no consulta hasta aplicar', () => {
    entrar('LECTOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges(); responder();
    const botones = Array.from(fixture.nativeElement.querySelectorAll('.periodos button')) as HTMLButtonElement[];
    expect(botones.map(b => b.textContent?.trim())).toEqual(['Hoy', 'Ayer', '7 días', 'Este mes', 'Fechas']);
    expect(fixture.nativeElement.querySelector('select')).toBeNull();
    for (const indice of [0, 1, 2, 3]) {
      botones[indice].click(); fixture.detectChanges();
      expect(botones[indice].getAttribute('aria-pressed')).toBe('true');
      const solicitud = mock.expectOne(r => r.url.endsWith('/resumen'));
      const esperado = rangoPeriodo((['hoy', 'ayer', 'semana', 'mes'] as const)[indice]);
      expect(solicitud.request.params.get('desde')).toBe(esperado.desde);
      expect(solicitud.request.params.get('hasta')).toBe(esperado.hasta);
      solicitud.flush(resumen);
      mock.expectNone(r => r.url.endsWith('/deudores'));
    }
    botones[4].click(); fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('input[type=date]').length).toBe(2);
    mock.expectNone(r => r.url.startsWith('/api/admin/'));
    fixture.componentInstance.rango = { desde: '2026-11-01', hasta: '2026-11-10' };
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    expect(fixture.componentInstance.aplicado).toEqual({ desde: '2026-11-01', hasta: '2026-11-10' });
    responder(false);
  });
  it('emite 2 GET iniciales, 1 por cambio y ninguno al pulsar el periodo activo', () => {
    entrar('ADMINISTRADOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    fixture.componentInstance.seleccionarPeriodo('mes'); responder();
    for (const periodo of ['hoy', 'ayer', 'semana', 'hoy'] as const) {
      fixture.componentInstance.seleccionarPeriodo(periodo);
      mock.expectNone(r => r.url.endsWith('/deudores'));
      responder(false);
      fixture.componentInstance.seleccionarPeriodo(periodo);
      mock.expectNone(r => r.url.startsWith('/api/admin/'));
    }
  });
  it('conserva deudores en curso y cancela periodos antiguos con respuestas fuera de orden', () => {
    entrar('LECTOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    const viejas = mock.match(r => r.url.endsWith('/resumen'));
    const deuda = mock.expectOne(r => r.url.endsWith('/deudores'));
    fixture.componentInstance.seleccionarPeriodo('hoy');
    const intermedias = mock.match(r => r.url.endsWith('/resumen'));
    fixture.componentInstance.seleccionarPeriodo('ayer');
    expect(viejas.concat(intermedias).every(r => r.cancelled)).toBe(true);
    expect(deuda.cancelled).toBe(false);
    mock.expectNone(r => r.url.endsWith('/deudores'));
    const nuevo = { ...resumen, periodo: { ...fixture.componentInstance.aplicado }, ventasPorEntrega: { importeVigenteActual: 1234, cantidadGuiasEntregadas: 1 } };
    mock.expectOne(r => r.url.endsWith('/resumen')).flush(nuevo); fixture.detectChanges();
    expect(fixture.componentInstance.resumen().dato).toEqual(nuevo);
    expect(fixture.componentInstance.deudores().cargando).toBe(true);
    expect(fixture.nativeElement.querySelector('.tarjetas')).not.toBeNull();
    expect(() => viejas[0].flush(resumen)).toThrow();
    expect(fixture.componentInstance.resumen().dato).toEqual(nuevo);
    deuda.flush({ totales: { tramos: [] }, clientes: { contenido: [] } });
  });
  it('expira la reutilizacion, actualiza explicitamente e invalida tras futuras escrituras', () => {
    let ahora = 100000; vi.spyOn(Date, 'now').mockImplementation(() => ahora);
    entrar('LECTOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges(); responder();
    ahora += 16000;
    fixture.componentInstance.seleccionarPeriodo('mes'); responder(false);
    ahora += 15000;
    fixture.componentInstance.seleccionarPeriodo('hoy'); responder();
    fixture.componentInstance.cargar(); responder();
    TestBed.inject(InicioService).invalidarDatos(); responder();
  });
  it('reintenta solo la seccion fallida sin recargar resultados correctos', () => {
    entrar('ADMINISTRADOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges();
    mock.expectOne(r => r.url.endsWith('/resumen')).flush(resumen);
    mock.expectOne(r => r.url.endsWith('/deudores')).flush({}, { status: 503, statusText: 'Unavailable' });
    fixture.componentInstance.reintentar();
    mock.expectNone(r => r.url.endsWith('/resumen'));
    mock.expectOne(r => r.url.endsWith('/deudores')).flush({ totales: { tramos: [] }, clientes: { contenido: [] } });
    fixture.componentInstance.seleccionarPeriodo('hoy'); responder(false);
  });
  it('cancela todo al destruir y no reutiliza datos al entrar con otro usuario', () => {
    entrar('ADMINISTRADOR'); const fixture = TestBed.createComponent(Inicio); fixture.detectChanges(); responder();
    fixture.componentInstance.seleccionarPeriodo('hoy');
    const pendientes = mock.match(r => r.url.startsWith('/api/admin/'));
    fixture.destroy(); expect(pendientes.every(r => r.cancelled)).toBe(true);
    auth.limpiar(); entrar('LECTOR');
    const otro = TestBed.createComponent(Inicio); otro.detectChanges();
    expect(otro.componentInstance.resumen().dato).toBeNull(); responder();
  });
});
