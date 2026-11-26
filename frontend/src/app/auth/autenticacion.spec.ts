import { TestBed } from '@angular/core/testing';
import { HttpClient, HttpParams, provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { AutenticacionService, Rol, Usuario } from './autenticacion.service';
import { autenticacionInterceptor } from './autenticacion.interceptor';
import { routes } from '../app.routes';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const usuario = (rol: Rol = 'VENDEDOR'): Usuario => ({ id: 1, nombre: 'Usuario de prueba', username: 'prueba', rol, activo: true });
const csrf = { headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'token-json-enmascarado' };

describe('Autenticación por sesión y transporte', () => {
  let auth: AutenticacionService;
  let http: HttpClient;
  let mock: HttpTestingController;
  let descriptorCanal: PropertyDescriptor | undefined;
  let canal: { onmessage: ((evento: MessageEvent) => void) | null; postMessage: ReturnType<typeof vi.fn> };
  beforeEach(() => {
    descriptorCanal = Object.getOwnPropertyDescriptor(window, 'BroadcastChannel');
    Object.defineProperty(window, 'BroadcastChannel', { configurable: true, value: class {
      onmessage: ((evento: MessageEvent) => void) | null = null;
      postMessage = vi.fn(); close = vi.fn();
      constructor() { canal = this; }
    } });
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting()] });
    auth = TestBed.inject(AutenticacionService); http = TestBed.inject(HttpClient); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => {
    try { mock.verify(); } finally {
      vi.restoreAllMocks();
      if (descriptorCanal) Object.defineProperty(window, 'BroadcastChannel', descriptorCanal);
      else Reflect.deleteProperty(window, 'BroadcastChannel');
    }
  });

  function completarLogin(rol: Rol = 'VENDEDOR'): void {
    mock.expectOne('/api/auth/csrf').flush(csrf);
    mock.expectOne('/api/auth/login').flush(null, { status: 204, statusText: 'No Content' });
    mock.expectOne('/api/auth/csrf').flush({ ...csrf, token: 'token-renovado' });
    mock.expectOne('/api/auth/me').flush(usuario(rol));
  }
  function entrar(rol: Rol = 'VENDEDOR'): void { auth.ingresar('prueba', 'clave-solo-prueba').subscribe(); completarLogin(rol); }
  function completarLogout(): void {
    mock.expectOne('/api/auth/csrf').flush(csrf);
    const post = mock.expectOne('/api/auth/logout');
    expect(post.request.headers.get('X-XSRF-TOKEN')).toBe(csrf.token);
    post.flush(null, { status: 204, statusText: 'No Content' });
  }

  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'])('obtiene CSRF, crea sesión y conserva el rol real %s', rol => {
    auth.ingresar('prueba', 'clave con ñ&+').subscribe();
    mock.expectOne('/api/auth/csrf').flush(csrf);
    const login = mock.expectOne('/api/auth/login');
    expect(login.request.body instanceof HttpParams).toBe(true);
    expect(login.request.body.get('username')).toBe('prueba');
    expect(login.request.body.get('password')).toBe('clave con ñ&+');
    expect(login.request.headers.get('X-XSRF-TOKEN')).toBe(csrf.token);
    expect(login.request.headers.has('Authorization')).toBe(false);
    expect(login.request.withCredentials).toBe(true);
    login.flush(null, { status: 204, statusText: 'No Content' });
    expect(auth.estaAutenticado()).toBe(false);
    mock.expectOne('/api/auth/csrf').flush({ ...csrf, token: 'nuevo' });
    mock.expectOne('/api/auth/me').flush(usuario(rol));
    expect(auth.usuario()).toEqual(usuario(rol));
    expect(auth.estaAutenticado()).toBe(true);
    expect(auth.cabecerasCsrf()['X-XSRF-TOKEN']).toBe('nuevo');
  });
  it.each([401, 403, 500])('limpia contexto si falla login con HTTP %s sin reintentar', status => {
    let codigo = 0;
    auth.ingresar('prueba', 'incorrecta').subscribe({ error: e => codigo = e.status });
    mock.expectOne('/api/auth/csrf').flush(csrf);
    mock.expectOne('/api/auth/login').flush({}, { status, statusText: 'Error' });
    expect(codigo).toBe(status); expect(auth.usuario()).toBeNull(); expect(auth.cabecerasCsrf()).toEqual({});
    mock.expectNone('/api/auth/me');
  });
  it('maneja error de conexión antes de enviar la contraseña', () => {
    let codigo = -1;
    auth.ingresar('prueba', 'clave').subscribe({ error: e => codigo = e.status });
    mock.expectOne('/api/auth/csrf').error(new ProgressEvent('error'));
    expect(codigo).toBe(0); expect(auth.estaAutenticado()).toBe(false); mock.expectNone('/api/auth/login');
  });
  it.each([{ ...usuario(), activo: false }, { ...usuario(), rol: 'OTRO' }])('rechaza identidad inactiva o rol desconocido', identidad => {
    let fallo = false;
    auth.ingresar('prueba', 'clave').subscribe({ error: () => fallo = true });
    mock.expectOne('/api/auth/csrf').flush(csrf);
    mock.expectOne('/api/auth/login').flush(null);
    mock.expectOne('/api/auth/csrf').flush(csrf);
    mock.expectOne('/api/auth/me').flush(identidad);
    expect(fallo).toBe(true); expect(auth.estaAutenticado()).toBe(false);
  });
  it('no publica identidad si falla la renovación CSRF tras el login', () => {
    auth.ingresar('prueba', 'clave').subscribe({ error: () => {} });
    mock.expectOne('/api/auth/csrf').flush(csrf);
    mock.expectOne('/api/auth/login').flush(null);
    mock.expectOne('/api/auth/csrf').flush({}, { status: 403, statusText: 'Forbidden' });
    expect(auth.usuario()).toBeNull(); expect(auth.cabecerasCsrf()).toEqual({}); mock.expectNone('/api/auth/me');
  });
  it('rechaza un contrato CSRF inesperado antes de enviar login', () => {
    auth.ingresar('prueba', 'clave').subscribe({ error: () => {} });
    mock.expectOne('/api/auth/csrf').flush({ ...csrf, headerName: 'Authorization' });
    expect(auth.estaAutenticado()).toBe(false); mock.expectNone('/api/auth/login');
  });
  it('solo envía cookies y token JSON en escrituras; conserva Idempotency-Key', () => {
    entrar();
    http.post('/api/clientes', {}, { headers: { 'Idempotency-Key': 'operacion-prueba' } }).subscribe();
    const post = mock.expectOne('/api/clientes');
    expect(post.request.headers.get(csrf.headerName)).toBe('token-renovado');
    expect(post.request.headers.get('Idempotency-Key')).toBe('operacion-prueba');
    expect(post.request.headers.has('Authorization')).toBe(false); post.flush({});
    http.get('/api/clientes').subscribe();
    const get = mock.expectOne('/api/clientes');
    expect(get.request.headers.has(csrf.headerName)).toBe(false); expect(get.request.withCredentials).toBe(true); get.flush([]);
  });
  it.each(['https://externo.example/api/datos', '//externo.example/api/datos', '/otra/ruta', '/api/\\externo.example'])('no añade secretos a %s', url => {
    entrar(); http.post(url, {}).subscribe();
    const request = mock.expectOne(url);
    expect(request.request.headers.has('Authorization')).toBe(false);
    expect(request.request.headers.has(csrf.headerName)).toBe(false); expect(request.request.withCredentials).toBe(false); request.flush({});
  });
  it('logout llama al servidor y borra identidad, token y peticiones pendientes', () => {
    entrar();
    http.get('/api/clientes').subscribe();
    const pendiente = mock.expectOne('/api/clientes');
    let cerrada = false; auth.cerrarSesion().subscribe(() => cerrada = true);
    expect(pendiente.cancelled).toBe(true); expect(auth.usuario()).toBeNull(); expect(cerrada).toBe(false);
    completarLogout(); expect(cerrada).toBe(true); expect(auth.cabecerasCsrf()).toEqual({});
    let restaurada = true; auth.restaurar().subscribe(v => restaurada = v); expect(restaurada).toBe(false);
    mock.expectNone('/api/auth/me');
  });
  it('un fallo de logout no se presenta como cierre confirmado y permite reintentar', () => {
    entrar(); let fallo = false;
    auth.cerrarSesion().subscribe({ error: () => fallo = true });
    mock.expectOne('/api/auth/csrf').flush(csrf);
    mock.expectOne('/api/auth/logout').error(new ProgressEvent('error'));
    expect(fallo).toBe(true); expect(auth.usuario()).toBeNull(); expect(auth.cabecerasCsrf()).toEqual({});
    auth.cerrarSesion().subscribe(); completarLogout();
  });
  it('restaura identidad con una sola consulta compartida al recargar, sin contraseña', () => {
    const resultados: boolean[] = [];
    auth.restaurar().subscribe(v => resultados.push(v)); auth.restaurar().subscribe(v => resultados.push(v));
    const me = mock.expectOne('/api/auth/me');
    expect(me.request.headers.has('Authorization')).toBe(false); expect(me.request.withCredentials).toBe(true);
    me.flush(usuario('LECTOR')); mock.expectOne('/api/auth/csrf').flush(csrf);
    expect(resultados).toEqual([true, true]); expect(auth.usuario()?.rol).toBe('LECTOR');
    auth.restaurar().subscribe(); mock.expectNone('/api/auth/me'); mock.expectNone('/api/auth/login');
  });
  it('un 401 durante restauración deja la pantalla protegida sin identidad', () => {
    let valida = true; auth.restaurar().subscribe(v => valida = v);
    mock.expectOne('/api/auth/me').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(valida).toBe(false); expect(auth.usuario()).toBeNull(); mock.expectNone('/api/auth/csrf');
  });
  it('cancela login/restauración al salir y no recupera identidad desde respuestas tardías', () => {
    auth.ingresar('prueba', 'clave').subscribe();
    const login = mock.expectOne('/api/auth/csrf'); auth.limpiar(); expect(login.cancelled).toBe(true);
    expect(auth.usuario()).toBeNull();
  });
  it('abandonar el login pendiente cancela la solicitud y elimina el CSRF provisional', () => {
    const suscripcion = auth.ingresar('prueba', 'clave').subscribe();
    mock.expectOne('/api/auth/csrf').flush(csrf);
    const request = mock.expectOne('/api/auth/login'); suscripcion.unsubscribe();
    expect(request.cancelled).toBe(true); expect(auth.cabecerasCsrf()).toEqual({}); expect(auth.estaAutenticado()).toBe(false);
  });
  it('un 401 de la API limpia sesión y cancela otras consultas; un 403 conserva identidad', () => {
    entrar();
    http.get('/api/clientes').subscribe({ error: () => {} });
    mock.expectOne('/api/clientes').flush({}, { status: 403, statusText: 'Forbidden' });
    expect(auth.estaAutenticado()).toBe(true);
    http.get('/api/clientes').subscribe({ error: () => {} });
    http.get('/api/guias').subscribe();
    const guias = mock.expectOne('/api/guias');
    mock.expectOne('/api/clientes').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.usuario()).toBeNull(); expect(guias.cancelled).toBe(true);
  });
  it('no escribe credenciales, autenticación ni CSRF en almacenamiento persistente o cookies JS', () => {
    const storage = vi.spyOn(Storage.prototype, 'setItem'); const cookies = vi.spyOn(document, 'cookie', 'set');
    entrar(); auth.limpiar(); expect(storage).not.toHaveBeenCalled(); expect(cookies).not.toHaveBeenCalled();
  });
  it('otra pestaña cancela solicitudes y limpia identidad y datos sin retransmitir secretos', () => {
    entrar('ADMINISTRADOR');
    expect(canal.postMessage).toHaveBeenCalledExactlyOnceWith('sesion-cambiada');
    http.get('/api/clientes').subscribe(); const pendiente = mock.expectOne('/api/clientes');
    canal.onmessage?.(new MessageEvent('message', { data: 'sesion-cambiada' }));
    expect(pendiente.cancelled).toBe(true); expect(auth.usuario()).toBeNull(); expect(auth.cabecerasCsrf()).toEqual({});
    expect(canal.postMessage).toHaveBeenCalledTimes(1);
  });
  it('protege /app, restaura al recargar y permite logout del servidor desde Inicio', async () => {
    const navegacion = RouterTestingHarness.create('/app');
    await vi.waitFor(() => mock.expectOne('/api/auth/me').flush({}, { status: 401, statusText: 'Unauthorized' }));
    const harness = await navegacion;
    expect(harness.routeNativeElement?.textContent).toContain('Iniciar sesión');
    entrar('LECTOR'); await harness.navigateByUrl('/app');
    mock.match(r => r.url.startsWith('/api/admin/reportes/')).forEach(r => r.flush({}, { status: 503, statusText: 'Unavailable' }));
    expect(harness.routeNativeElement?.textContent).toContain('LECTOR');
    harness.routeNativeElement?.querySelector<HTMLButtonElement>('.salir')?.click(); completarLogout();
    await harness.fixture.whenStable(); await harness.navigateByUrl('/app');
    expect(harness.routeNativeElement?.textContent).toContain('Iniciar sesión'); expect(auth.usuario()).toBeNull();
  });
  it('integra formulario, login y renovación CSRF antes de navegar a Inicio', async () => {
    const harness = await RouterTestingHarness.create('/login'); const host = harness.routeNativeElement!;
    const nombre = host.querySelector<HTMLInputElement>('#usuario')!; const password = host.querySelector<HTMLInputElement>('#password')!;
    nombre.value = 'prueba'; nombre.dispatchEvent(new Event('input'));
    password.value = 'clave-simulada'; password.dispatchEvent(new Event('input'));
    host.querySelector('form')!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    completarLogin('ADMINISTRADOR');
    await harness.fixture.whenStable(); harness.detectChanges();
    mock.match(r => r.url.startsWith('/api/admin/reportes/')).forEach(r => r.flush({}, { status: 503, statusText: 'Unavailable' }));
    expect(harness.routeNativeElement?.textContent).toContain('Inicio'); expect(harness.routeNativeElement?.textContent).toContain('ADMINISTRADOR');
    expect(password.value).toBe('');
  });
});
