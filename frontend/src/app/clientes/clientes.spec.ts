import { TestBed } from '@angular/core/testing';
import { signal, WritableSignal } from '@angular/core';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AutenticacionService, Usuario, Rol } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { routes } from '../app.routes';
import { Clientes } from './clientes';

const fila = (id = 1, activo = true) => ({ id, nombre: `Cliente de prueba ${id}`, documento: null, activo });
describe('Listado de clientes', () => {
  let mock: HttpTestingController;
  let cierre: Subject<void>;
  let usuario: WritableSignal<Usuario | null>;
  beforeEach(() => {
    usuario = signal<Usuario | null>({ id: 1, nombre: 'Prueba', username: 'prueba', rol: 'ADMINISTRADOR', activo: true });
    cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes),
      provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(),
        restaurar: () => { throw new Error('No debe restaurar en componente directo'); },
        alCerrar: cierre, limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({}) } },
    ] });
    mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => mock.verify());
  const peticion = () => mock.expectOne(r => r.url === '/api/clientes');
  const crear = () => { const f = TestBed.createComponent(Clientes); f.detectChanges(); return f; };

  it.each<Rol>(['ADMINISTRADOR','VENDEDOR','LECTOR'])('permite lectura para %s sin consultas administrativas', rol => {
    usuario.update(u => u ? { ...u, rol } : null);
    const f = crear(); const req = peticion();
    expect(req.request.method).toBe('GET'); expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.has('Authorization')).toBe(false);
    expect(req.request.params.get('page')).toBe('0'); expect(req.request.params.get('size')).toBe('20');
    req.flush([fila()]); f.detectChanges();
    expect(f.nativeElement.querySelectorAll('tbody tr').length).toBe(1);
    const alta = f.nativeElement.querySelector('.nuevo-cliente');
    if (rol === 'LECTOR') expect(alta).toBeNull();
    else expect(alta?.getAttribute('href')).toBe('/app/clientes/nuevo');
    mock.expectNone(r => r.url.includes('/admin/'));
  });
  it('muestra seis filas y enlaces a sus identificadores reales sin importes inventados', () => {
    const f = crear(); peticion().flush(Array.from({ length: 6 }, (_, i) => fila(i+1, i !== 5))); f.detectChanges();
    expect(f.nativeElement.querySelectorAll('tbody tr').length).toBe(6);
    expect(f.nativeElement.textContent).toContain('Sin documento'); expect(f.nativeElement.textContent).toContain('Inactivo');
    expect(f.nativeElement.textContent).not.toContain('S/'); expect(f.nativeElement.querySelectorAll('tbody a').length).toBe(6);
    expect(f.nativeElement.querySelector('tbody a')?.getAttribute('href')).toBe('/app/clientes/1');
  });
  it('envía nombre parcial y documento como dni, combinados, sin consulta por cada pulsación', () => {
    const f = crear(); peticion().flush([]);
    f.componentInstance.nombre = '  prueba %_  '; f.componentInstance.documento = ' 00123456 ';
    mock.expectNone(r => r.url === '/api/clientes'); f.componentInstance.buscar();
    const req = peticion(); expect(req.request.params.get('nombre')).toBe('prueba %_');
    expect(req.request.params.get('dni')).toBe('00123456'); expect(req.request.params.has('activo')).toBe(false); req.flush([]);
  });
  it('no duplica solicitudes idénticas, cancela anteriores y evita respuestas obsoletas', () => {
    const f = crear(); const vieja = peticion();
    f.componentInstance.cargar(); mock.expectNone(r => r.url === '/api/clientes');
    f.componentInstance.nombre = 'nuevo'; f.componentInstance.buscar(); expect(vieja.cancelled).toBe(true);
    peticion().flush([fila(9)]); expect(() => vieja.flush([fila(1)])).toThrow();
    expect(f.componentInstance.filas()[0].id).toBe(9); f.componentInstance.buscar(); mock.expectNone('/api/clientes');
  });
  it('pagina sin inventar totales y vuelve de una página vacía', () => {
    const f = crear(); peticion().flush(Array.from({ length: 20 }, (_, i) => fila(i+1)));
    expect(f.componentInstance.siguiente()).toBe(true); f.componentInstance.pagina(1);
    const req = peticion(); expect(req.request.params.get('page')).toBe('1'); req.flush([]);
    expect(f.componentInstance.siguiente()).toBe(false); f.componentInstance.pagina(-1); peticion().flush([fila()]);
    expect(f.componentInstance.consulta().page).toBe(0);
  });
  it('reinicia página al buscar, cambiar tamaño o limpiar', () => {
    const f = crear(); peticion().flush(Array.from({ length: 20 }, (_, i) => fila(i+1)));
    f.componentInstance.pagina(1); peticion().flush([fila()]);
    f.componentInstance.tamano = 50; f.componentInstance.nombre = 'otro'; f.componentInstance.buscar();
    const req = peticion(); expect(req.request.params.get('page')).toBe('0'); expect(req.request.params.get('size')).toBe('50'); req.flush([]);
    f.componentInstance.limpiarBusqueda(); const limpia = peticion(); expect(limpia.request.params.has('nombre')).toBe(false); limpia.flush([]);
  });
  it('distingue carga y vacío; Actualizar fuerza una nueva lectura', () => {
    const f = crear(); expect(f.nativeElement.textContent).toContain('Cargando clientes');
    peticion().flush([]); f.detectChanges(); expect(f.nativeElement.textContent).toContain('No hay clientes');
    f.componentInstance.cargar(true); peticion().flush([fila()]); expect(f.componentInstance.filas().length).toBe(1);
  });
  it.each([0,400,403,500,503])('maneja HTTP %s sin mostrar cuerpos o datos antiguos', codigo => {
    const f = crear(); const req = peticion();
    if (codigo === 0) req.error(new ProgressEvent('error')); else req.flush({ mensaje: 'detalle-privado' }, { status: codigo, statusText: 'Error' });
    f.detectChanges(); expect(f.nativeElement.textContent).not.toContain('detalle-privado');
    expect(f.componentInstance.filas()).toEqual([]); expect(f.componentInstance.error()).not.toBe('');
    if (codigo === 403) expect(f.nativeElement.textContent).not.toContain('Reintentar');
    else { f.componentInstance.cargar(true); peticion().flush([fila()]); }
  });
  it('401 limpia estado a través del interceptor y redirige a Login', async () => {
    const f = crear(); peticion().flush({}, { status: 401, statusText: 'Unauthorized' });
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login'));
    expect(usuario()).toBeNull(); expect(f.componentInstance.filas()).toEqual([]);
  });
  it('cierre de sesión u otra pestaña cancela y borra filtros y resultados', () => {
    const f = crear(); const inicial = peticion(); inicial.flush([fila()]);
    f.componentInstance.nombre = 'privado'; f.componentInstance.documento = '00123456'; f.componentInstance.buscar();
    const req = peticion();
    usuario.set(null); cierre.next(); expect(req.cancelled).toBe(true);
    expect(f.componentInstance.filas()).toEqual([]); expect(f.componentInstance.nombre).toBe('');
    expect(f.componentInstance.documento).toBe('');
    expect(f.componentInstance.consulta()).toEqual({ page: 0, size: 20, nombre: '', dni: '' });
  });
  it('destruir la pantalla cancela HTTP', () => { const f = crear(); const req = peticion(); f.destroy(); expect(req.cancelled).toBe(true); });
  it('rechaza respuestas ajenas al contrato', () => {
    const f = crear(); peticion().flush({ content: [fila()] }); expect(f.componentInstance.error()).not.toBe(''); expect(f.componentInstance.filas()).toEqual([]);
  });
  it('sin sesión no solicita datos', () => {
    usuario.set(null); const f = crear(); expect(f.componentInstance.codigo()).toBe(401); mock.expectNone('/api/clientes');
  });
});

describe('Ruta Clientes y navegación móvil con sesión', () => {
  let mock: HttpTestingController;
  beforeEach(() => {
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.setAttribute('open',''); } });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', { configurable: true, value: function(this: HTMLDialogElement) { this.removeAttribute('open'); this.dispatchEvent(new Event('close')); } });
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting()] });
    mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => mock.verify());
  it('restaura sesión al entrar directamente, muestra un solo título y cierra el menú al elegir Clientes', async () => {
    const pendiente = RouterTestingHarness.create('/app/clientes');
    await vi.waitFor(() => mock.expectOne('/api/auth/me').flush({ id: 1, nombre: 'Lectura', username: 'lector', rol: 'LECTOR', activo: true }));
    mock.expectOne('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'csrf-fixture' });
    const harness = await pendiente;
    mock.expectOne(r => r.url === '/api/clientes').flush([fila()]); harness.detectChanges();
    const host = harness.routeNativeElement!;
    expect(host.querySelectorAll('h1').length).toBe(1); expect(host.querySelector('h1')?.textContent).toBe('Clientes');
    expect(host.querySelector('.lateral a[aria-current=page]')?.textContent).toBe('Clientes');
    host.querySelector<HTMLButtonElement>('.menu')!.click(); harness.detectChanges();
    expect(host.querySelector<HTMLDialogElement>('dialog')!.open).toBe(true);
    host.querySelector<HTMLAnchorElement>('dialog a[href="/app/clientes"]')!.click();
    await harness.fixture.whenStable(); harness.detectChanges();
    expect(host.querySelector<HTMLDialogElement>('dialog')!.open).toBe(false);
    mock.expectNone(r => r.url.includes('/admin/'));
  });
});
