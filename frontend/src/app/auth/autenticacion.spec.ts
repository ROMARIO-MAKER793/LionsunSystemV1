import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { AutenticacionService, Rol, Usuario } from './autenticacion.service';
import { autenticacionInterceptor } from './autenticacion.interceptor';
import { routes } from '../app.routes';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const usuario = (rol: Rol = 'VENDEDOR'): Usuario => ({ id: 1, nombre: 'Usuario de prueba', username: 'prueba', rol, activo: true });
const csrf = { headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'token-json-enmascarado' };

describe('Autenticación y transporte', () => {
  let auth: AutenticacionService;
  let http: HttpClient;
  let mock: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting()] });
    auth = TestBed.inject(AutenticacionService);
    http = TestBed.inject(HttpClient);
    mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { mock.verify(); });

  function entrar(rol: Rol = 'VENDEDOR'): void {
    auth.ingresar('prueba', 'clave-solo-prueba').subscribe();
    mock.expectOne('/api/auth/me').flush(usuario(rol));
    mock.expectOne('/api/auth/csrf').flush(csrf);
  }
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'])('conserva identidad y rol real %s tras completar CSRF', rol => {
    auth.ingresar('prueba', 'clave-solo-prueba').subscribe();
    const me = mock.expectOne('/api/auth/me');
    expect(me.request.headers.get('Authorization')).toBe('Basic ' + btoa('prueba:clave-solo-prueba'));
    expect(me.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(me.request.withCredentials).toBe(true);
    me.flush(usuario(rol));
    expect(auth.estaAutenticado()).toBe(false);
    const token = mock.expectOne('/api/auth/csrf');
    expect(token.request.headers.has('Authorization')).toBe(true);
    token.flush(csrf);
    expect(auth.usuario()).toEqual(usuario(rol));
    expect(auth.estaAutenticado()).toBe(true);
  });
  it.each([401, 403, 500])('limpia el contexto ante HTTP %s', status => {
    let codigo = 0;
    auth.ingresar('prueba', 'incorrecta').subscribe({ error: e => codigo = e.status });
    mock.expectOne('/api/auth/me').flush({}, { status, statusText: 'Error' });
    expect(codigo).toBe(status);
    expect(auth.usuario()).toBeNull();
    expect(auth.cabeceras()).toEqual({});
    expect(auth.cabecerasCsrf()).toEqual({});
    mock.expectNone('/api/auth/csrf');
  });
  it('maneja error de conexión', () => {
    let codigo = -1;
    auth.ingresar('prueba', 'clave').subscribe({ error: e => codigo = e.status });
    mock.expectOne('/api/auth/me').error(new ProgressEvent('error'));
    expect(codigo).toBe(0);
    expect(auth.estaAutenticado()).toBe(false);
  });
  it.each([{ ...usuario(), activo: false }, { ...usuario(), rol: 'OTRO' }])('rechaza identidad inactiva o rol desconocido', identidad => {
    let fallo = false;
    auth.ingresar('prueba', 'clave').subscribe({ error: () => fallo = true });
    mock.expectOne('/api/auth/me').flush(identidad);
    expect(fallo).toBe(true);
    expect(auth.estaAutenticado()).toBe(false);
    mock.expectNone('/api/auth/csrf');
  });
  it('no conserva credenciales si falla CSRF', () => {
    auth.ingresar('prueba', 'clave').subscribe({ error: () => {} });
    mock.expectOne('/api/auth/me').flush(usuario());
    mock.expectOne('/api/auth/csrf').flush({}, { status: 403, statusText: 'Forbidden' });
    expect(auth.usuario()).toBeNull();
    expect(auth.cabeceras()).toEqual({});
  });
  it('rechaza un contrato CSRF inesperado', () => {
    auth.ingresar('prueba', 'clave').subscribe({ error: () => {} });
    mock.expectOne('/api/auth/me').flush(usuario());
    mock.expectOne('/api/auth/csrf').flush({ ...csrf, headerName: 'Authorization' });
    expect(auth.estaAutenticado()).toBe(false);
    expect(auth.cabeceras()).toEqual({});
  });
  it('usa token JSON solo en escrituras y conserva Idempotency-Key del llamador', () => {
    entrar();
    http.post('/api/clientes', {}, { headers: { 'Idempotency-Key': 'operacion-prueba' } }).subscribe();
    const post = mock.expectOne('/api/clientes');
    expect(post.request.headers.get(csrf.headerName)).toBe(csrf.token);
    expect(post.request.headers.get('Idempotency-Key')).toBe('operacion-prueba');
    post.flush({});
    http.get('/api/clientes').subscribe();
    const get = mock.expectOne('/api/clientes');
    expect(get.request.headers.has(csrf.headerName)).toBe(false);
    get.flush([]);
  });
  it.each(['https://externo.example/api/datos', '//externo.example/api/datos', '/otra/ruta', '/api/\\externo.example'])('no añade secretos a %s', url => {
    entrar();
    http.post(url, {}).subscribe();
    const request = mock.expectOne(url);
    expect(request.request.headers.has('Authorization')).toBe(false);
    expect(request.request.headers.has(csrf.headerName)).toBe(false);
    expect(request.request.withCredentials).toBe(false);
    request.flush({});
  });
  it('logout borra todo el contexto y no envía Basic ni CSRF después', () => {
    entrar(); auth.limpiar();
    expect(auth.usuario()).toBeNull();
    expect(auth.estaAutenticado()).toBe(false);
    expect(auth.cabecerasCsrf()).toEqual({});
    http.post('/api/prueba', {}).subscribe();
    const request = mock.expectOne('/api/prueba');
    expect(request.request.headers.has('Authorization')).toBe(false);
    expect(request.request.headers.has(csrf.headerName)).toBe(false);
    request.flush({});
    mock.expectNone('/logout');
  });
  it('cancela login pendiente al salir', () => {
    auth.ingresar('prueba', 'clave').subscribe();
    mock.expectOne('/api/auth/me').flush(usuario());
    const request = mock.expectOne('/api/auth/csrf');
    auth.limpiar();
    expect(request.cancelled).toBe(true);
    expect(auth.usuario()).toBeNull();
  });
  it('borra credenciales provisionales al abandonar un login pendiente', () => {
    const suscripcion = auth.ingresar('prueba', 'clave').subscribe();
    const request = mock.expectOne('/api/auth/me');
    suscripcion.unsubscribe();
    expect(request.cancelled).toBe(true);
    expect(auth.cabeceras()).toEqual({});
    expect(auth.estaAutenticado()).toBe(false);
  });
  it('no escribe credenciales en almacenamiento persistente ni cookies JavaScript', () => {
    const local = vi.spyOn(Storage.prototype, 'setItem');
    const cookies = vi.spyOn(document, 'cookie', 'set');
    entrar(); auth.limpiar();
    expect(local).not.toHaveBeenCalled();
    expect(cookies).not.toHaveBeenCalled();
    local.mockRestore(); cookies.mockRestore();
  });
  it('protege /app al iniciar sin contexto y permite acceso tras autenticar', async () => {
    const harness = await RouterTestingHarness.create('/app');
    expect(harness.routeNativeElement?.textContent).toContain('Iniciar sesión');
    entrar('LECTOR');
    await harness.navigateByUrl('/app');
    expect(harness.routeNativeElement?.textContent).toContain('Usuario de prueba');
    expect(harness.routeNativeElement?.textContent).toContain('LECTOR');
    const boton = harness.routeNativeElement?.querySelector('button');
    boton?.click();
    await harness.fixture.whenStable();
    expect(auth.usuario()).toBeNull();
    await harness.navigateByUrl('/app');
    expect(harness.routeNativeElement?.textContent).toContain('Iniciar sesión');
  });
  it('integra formulario, identidad y CSRF antes de navegar a bienvenida', async () => {
    const harness = await RouterTestingHarness.create('/login');
    const host = harness.routeNativeElement!;
    const nombre = host.querySelector<HTMLInputElement>('#usuario')!;
    const password = host.querySelector<HTMLInputElement>('#password')!;
    nombre.value = 'prueba'; nombre.dispatchEvent(new Event('input'));
    password.value = 'clave-simulada'; password.dispatchEvent(new Event('input'));
    host.querySelector('form')!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    mock.expectOne('/api/auth/me').flush(usuario('ADMINISTRADOR'));
    expect(auth.estaAutenticado()).toBe(false);
    mock.expectOne('/api/auth/csrf').flush(csrf);
    await harness.fixture.whenStable(); harness.detectChanges();
    expect(harness.routeNativeElement?.textContent).toContain('Bienvenido');
    expect(harness.routeNativeElement?.textContent).toContain('ADMINISTRADOR');
  });
});
