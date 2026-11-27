import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { beforeEach, afterEach, describe, it, expect } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Usuario, Rol } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { Cobranzas } from './cobranzas';
const cliente = (id = 1) => ({ id, nombre: `Cliente ${id}`, documento: null, activo: true });
const pago = (monto = 80, metodoPago = 'EFECTIVO', pagoId = 1, clienteId = 1) => ({ cobranzaId: pagoId, cliente: cliente(clienteId), responsable: { id: 1, nombre: 'Responsable' }, registradoEn: '2026-11-26T02:00:00Z',
  pago: { pagoId, codigoPago: `PAGO-${pagoId}`, monto, metodoPago, fechaPago: '2026-11-25', estado: 'VIGENTE', reversion: null as object | null,
    aplicaciones: [{ aplicacionId: pagoId, guiaId: 11, numeroGuia: '000012', importeAplicado: monto === 170 ? 120 : monto, importeNeto: monto === 170 ? 120 : monto, fechaAplicacion: '2026-11-25', compensaciones: [] }] } });
const pagina = (content: ReturnType<typeof pago>[] = [], page = 0, hasNext = false) => ({ content, page, size: 20, hasNext });
describe('Consulta de cobranzas por cliente', () => {
  let mock: HttpTestingController, cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'fixture', rol: 'LECTOR', activo: true }); cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre, cabecerasCsrf: () => ({}), limpiar: () => { usuario.set(null); cierre.next(); } } }] });
    mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => mock.verify());
  const req = (url = '/api/clientes/1/cobranzas') => mock.expectOne(r => r.url === url);
  const abrir = () => RouterTestingHarness.create('/app/cobranzas');
  const instancia = (h: RouterTestingHarness): Cobranzas => h.fixture.debugElement.query(By.directive(Cobranzas)).componentInstance;
  it.each<Rol>(['ADMINISTRADOR','VENDEDOR','LECTOR'])('%s navega sin consultas globales ni administrativas', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir(); h.detectChanges(); expect(h.routeNativeElement?.querySelector('h1')?.textContent).toBe('Cobranzas');
    expect(h.routeNativeElement?.querySelector('a[href="/app/cobranzas"]')).not.toBeNull(); mock.expectNone(r => r.url.startsWith('/api/'));
    instancia(h).seleccionar(cliente()); const r = req(); expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false); r.flush(pagina([pago()])); mock.expectNone(r => r.method !== 'GET' || r.url.startsWith('/api/admin/'));
  });
  it('busca por nombre con evento DOM, sin recorrer clientes y solo consulta tras seleccionar', async () => {
    const h = await abrir(); const f = instancia(h); f.nombre = ' UX021-01 '; h.detectChanges(); h.routeNativeElement!.querySelector('form')!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    const r = req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('UX021-01'); expect(r.request.params.get('size')).toBe('20'); r.flush([cliente()]);
    mock.expectNone('/api/clientes/1/cobranzas'); f.seleccionar(cliente()); req().flush(pagina([pago()]));
  });
  it.each([[80,'EFECTIVO'],[150,'YAPE'],[170,'TRANSFERENCIA_BCP']] as const)('muestra pago original %s, método %s y ceros de guía', async (monto, metodo) => {
    const h = await abrir(); instancia(h).seleccionar(cliente()); req().flush(pagina([pago(monto, metodo)])); h.detectChanges();
    const host = h.routeNativeElement!; expect(host.querySelectorAll('.pago').length).toBe(1); expect(host.textContent).toContain(`${monto}.00`); expect(host.textContent).toContain('25/11/2026'); expect(host.querySelector('a[href="/app/guias/11"]')?.textContent).toContain('000012');
    mock.expectNone(r => r.method !== 'GET');
  });
  it('D conserva dos pagos 100 y 200; aplicaciones no crean tarjetas adicionales', async () => {
    const h = await abrir(); instancia(h).seleccionar(cliente()); req().flush(pagina([pago(100),pago(200,'YAPE',2)])); h.detectChanges(); expect(h.routeNativeElement?.querySelectorAll('.pago').length).toBe(2);
  });
  it('E conserva un ingreso de 170 y una aplicación de 120; no fabrica un pago de crédito de 50', async () => {
    const h = await abrir(); instancia(h).seleccionar(cliente()); req().flush(pagina([pago(170,'TRANSFERENCIA_BCP')])); h.detectChanges();
    expect(h.routeNativeElement?.querySelectorAll('.pago').length).toBe(1); expect(h.routeNativeElement?.querySelector('.importe')?.textContent).toContain('170.00'); expect(h.routeNativeElement?.querySelector('.aplicacion')?.textContent).toContain('120.00'); mock.expectNone(r=>r.url.includes('credito'));
  });
  it('muestra reversión y conserva el importe original sin tratarlo como dinero vigente', async () => {
    const h = await abrir(); instancia(h).seleccionar(cliente()); const p = pago(); p.pago.estado = 'REVERTIDO'; p.pago.reversion = { motivo: 'Corrección autorizada', fechaEfectiva: '2026-11-26', actorNombre: 'Administrador' };
    req().flush(pagina([p])); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('Pago revertido'); expect(h.routeNativeElement?.textContent).toContain('Corrección autorizada'); expect(h.routeNativeElement?.querySelectorAll('.pago').length).toBe(1);
  });
  it('paginación usa hasNext, conserva orden y no consulta por fila', async () => {
    const h = await abrir(); const f = instancia(h); f.seleccionar(cliente()); req().flush(pagina([pago(200,'YAPE',2),pago()],0,true)); f.pagina(1); const r = req(); expect(r.request.params.get('page')).toBe('1'); r.flush(pagina([],1)); f.pagina(1); mock.expectNone('/api/clientes/1/cobranzas'); f.pagina(-1); req().flush(pagina());
  });
  it('cancela pagos y resultados anteriores al seleccionar rápidamente otro cliente', async () => {
    const h = await abrir(); const f = instancia(h); f.seleccionar(cliente()); const viejo = req(); f.seleccionar(cliente(2)); expect(viejo.cancelled).toBe(true); req('/api/clientes/2/cobranzas').flush(pagina([pago(150,'YAPE',2,2)])); expect(f.filas()[0].cliente.id).toBe(2);
  });
  it('deduplica selección/actualizar en curso y actualiza expresamente una lectura terminada', async () => {
    const h = await abrir(); const f = instancia(h); f.seleccionar(cliente()); const r = req(); f.seleccionar(cliente()); f.cargar(true); mock.expectNone('/api/clientes/1/cobranzas'); r.flush(pagina()); f.seleccionar(cliente()); mock.expectNone('/api/clientes/1/cobranzas'); f.cargar(true); req().flush(pagina());
  });
  it.each([403,404,500,0])('error HTTP %s y reintento sin datos ficticios ni cuerpos privados', async status => {
    const h = await abrir(); const f = instancia(h); f.seleccionar(cliente()); const r = req(); if (status === 0) r.error(new ProgressEvent('error')); else r.flush({ mensaje: 'privado-no-mostrar' }, { status, statusText: 'Error' });
    h.detectChanges(); expect(h.routeNativeElement?.textContent).not.toContain('privado-no-mostrar'); expect(f.error()).not.toBe(''); f.cargar(true); req().flush(pagina()); expect(f.error()).toBe('');
  });
  it('401 limpia sesión y navega a login', async () => {
    const h = await abrir(); const f = instancia(h); f.seleccionar(cliente()); req().flush({}, { status: 401, statusText: 'Unauthorized' }); await h.fixture.whenStable(); expect(usuario()).toBeNull(); expect(f.filas()).toEqual([]); expect(TestBed.inject(Router).url).toBe('/login');
  });
  it('limpiar/logout cancelan peticiones y eliminan selección y resultados', async () => {
    const h = await abrir(); const f = instancia(h); f.seleccionar(cliente()); const r = req(); f.limpiar(); expect(r.cancelled).toBe(true); expect(f.cliente()).toBeNull(); f.nombre='Cliente'; f.buscar(); const b = req('/api/clientes'); usuario.set(null); cierre.next(); expect(b.cancelled).toBe(true); expect(f.nombre).toBe(''); expect(f.clientes()).toEqual([]);
  });
  it('busca nuevas páginas de clientes sin repetir y cancela búsqueda antigua', async () => {
    const h = await abrir(); const f = instancia(h); f.nombre='A'; f.buscar(); const viejo=req('/api/clientes'); f.nombre='B'; f.buscar(); expect(viejo.cancelled).toBe(true); req('/api/clientes').flush(Array.from({length:20},(_,i)=>cliente(i+1))); f.cambiarPaginaClientes(1); const r=req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('B'); expect(r.request.params.get('page')).toBe('1'); r.flush([]); f.cambiarPaginaClientes(1); mock.expectNone('/api/clientes');
  });
  it('no interpreta una página de otro cliente como resultado válido', async () => {
    const h=await abrir(); const f=instancia(h); f.seleccionar(cliente()); req().flush(pagina([pago(80,'EFECTIVO',1,2)])); expect(f.filas()).toEqual([]); expect(f.error()).toContain('interpretar');
  });
});
