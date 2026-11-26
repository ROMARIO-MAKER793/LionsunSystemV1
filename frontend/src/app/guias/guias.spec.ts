import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Rol, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { Guias } from './guias';
import { GuiasService } from './guias.service';

const guia = (numero = '000012', clienteId = 1, id = 11) => ({ id, numeroGuia: numero, clienteId, fechaEntrega: '2026-11-25', importeVigente: 200, saldoPendiente: 120, estado: 'VIGENTE' });
const cliente = (id = 1) => ({ id, nombre: `Cliente real de respuesta ${id}`, documento: '00123456', activo: true });
const pagina = (content = [guia()], page = 0, hasNext = false) => ({ content, page, size: 20, hasNext });
describe('Guías: consultas reales con HTTP simulado', () => {
  const usuario = signal<Usuario | null>(null);
  let cierre: Subject<void>;
  let mock: HttpTestingController;
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'prueba', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.setAttribute('open', ''); } });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', { configurable: true, value: function(this: HTMLDialogElement) { this.removeAttribute('open'); this.dispatchEvent(new Event('close')); } });
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()),
        alCerrar: cierre, limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({}) } },
    ] }); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => mock.verify());
  const abrir = () => RouterTestingHarness.create('/app/guias');
  const instancia = (h: RouterTestingHarness): Guias => h.fixture.debugElement.query(By.directive(Guias)).componentInstance;
  const req = (url: string) => mock.expectOne(r => r.url === url);
  function buscar(f: Guias, numero = '000012') { f.numero = numero; f.buscarNumero(); return req('/api/guias'); }
  it('no inventa listado general: abre sin consultas y con un único título y enlace activo', async () => {
    const h = await abrir(); h.detectChanges(); expect(h.routeNativeElement?.querySelector('h1')?.textContent).toBe('Guías');
    expect(h.routeNativeElement?.querySelectorAll('h1').length).toBe(1);
    expect(h.routeNativeElement?.querySelector('.lateral a[aria-current=page]')?.textContent).toBe('Guías');
    expect(h.routeNativeElement?.querySelector('.tabla')).toBeNull(); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'])('%s busca por número usando sesión, sin login repetido ni reportes', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir(); const r = buscar(instancia(h));
    expect(r.request.method).toBe('GET'); expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false);
    expect(r.request.params.keys()).toEqual(['numero']); expect(r.request.params.get('numero')).toBe('000012');
    r.flush(guia()); req('/api/clientes/1').flush(cliente()); h.detectChanges();
    expect(h.routeNativeElement?.textContent).toContain(cliente().nombre); mock.expectNone(r => r.url.includes('/admin/') || r.url.includes('/auth/login'));
  });
  it('conserva ceros, fechas, importes PEN y enlaza al detalle por ID real', async () => {
    const h = await abrir(); buscar(instancia(h)).flush({ ...guia(), estado: 'ANULADA', importeVigente: 0, saldoPendiente: 0 }); req('/api/clientes/1').flush(cliente()); h.detectChanges();
    const tabla = h.routeNativeElement!.querySelector('.tabla')!; expect(tabla.textContent).toContain('000012'); expect(tabla.textContent).toContain('25/11/2026');
    expect(tabla.textContent).toContain('S/ 0.00'); expect(tabla.textContent).toContain('Anulada');
    expect(tabla.querySelector('td:first-child a')?.getAttribute('href')).toBe('/app/guias/11');
    expect(tabla.querySelector('td:nth-child(2) a')?.getAttribute('href')).toBe('/app/clientes/1');
  });
  it.each(['12345', '1234567', '12A456', '1e0001', ''])('rechaza número inválido %j sin petición', async numero => {
    const h = await abrir(); const f = instancia(h); f.numero = numero; f.buscarNumero(); expect(f.validacion()).not.toBe(''); mock.expectNone('/api/guias');
  });
  it('busca clientes por nombre, sin consultar sus guías hasta seleccionar uno', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.nombreCliente = '  prueba  '; f.buscarClientes();
    const r = req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('prueba'); expect(r.request.params.get('size')).toBe('20'); expect(r.request.params.has('activo')).toBe(false);
    r.flush([cliente()]); mock.expectNone(r => r.url.endsWith('/guias')); f.seleccionar(cliente()); req('/api/clientes/1/guias').flush(pagina());
    mock.expectNone('/api/clientes/1'); h.detectChanges(); expect(h.routeNativeElement?.querySelector('tbody')?.textContent).toContain(cliente().nombre);
  });
  it('veinte guías de un cliente usan un único GET y el nombre seleccionado, sin N+1', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.seleccionar(cliente());
    const r = req('/api/clientes/1/guias'); expect(r.request.params.keys().sort()).toEqual(['page', 'size']);
    r.flush(pagina(Array.from({ length: 20 }, (_, i) => guia(String(i).padStart(6, '0'), 1, i+1)))); h.detectChanges();
    expect(h.routeNativeElement?.querySelectorAll('tbody tr').length).toBe(20); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('página guías según hasNext y conserva el orden del servidor', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.seleccionar(cliente()); req('/api/clientes/1/guias').flush(pagina([guia('000020'), guia('000010', 1, 12)], 0, true));
    expect(f.filas().map(g => g.numeroGuia)).toEqual(['000020', '000010']); f.pagina(1); const siguiente = req('/api/clientes/1/guias'); expect(siguiente.request.params.get('page')).toBe('1'); siguiente.flush(pagina([], 1));
    f.pagina(1); mock.expectNone('/api/clientes/1/guias'); f.pagina(-1); req('/api/clientes/1/guias').flush(pagina());
  });
  it('página clientes con la búsqueda aplicada aunque cambie el borrador', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.nombreCliente = 'aplicada'; f.buscarClientes(); req('/api/clientes').flush(Array.from({ length: 20 }, (_, i) => cliente(i+1)));
    f.nombreCliente = 'todavía no buscada'; f.paginaClientes(1); const r = req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('aplicada'); r.flush([]);
    f.paginaClientes(-1); const anterior = req('/api/clientes'); expect(anterior.request.params.get('nombre')).toBe('aplicada'); anterior.flush([]);
  });
  it('evita peticiones idénticas y Actualizar fuerza una nueva consulta', async () => {
    const h = await abrir(); const f = instancia(h); const r = buscar(f); f.buscarNumero(); f.actualizar(); mock.expectNone('/api/guias'); r.flush(guia()); req('/api/clientes/1').flush(cliente());
    f.buscarNumero(); mock.expectNone('/api/guias'); f.actualizar(); req('/api/guias').flush(guia()); req('/api/clientes/1').flush(cliente());
  });
  it('cancela búsquedas y nombres obsoletos sin permitir respuestas fuera de orden', async () => {
    const h = await abrir(); const f = instancia(h); const vieja = buscar(f); const nueva = buscar(f, '000013'); expect(vieja.cancelled).toBe(true); expect(() => vieja.flush(guia())).toThrow();
    nueva.flush(guia('000013')); const nombreViejo = req('/api/clientes/1'); buscar(f, '000014').flush(guia('000014', 2)); expect(nombreViejo.cancelled).toBe(true);
    req('/api/clientes/2').flush(cliente(2)); expect(f.filas()[0].numeroGuia).toBe('000014'); expect(f.cliente()?.id).toBe(2);
  });
  it('doble Actualizar por cliente no cancela ni duplica los GET en curso', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.seleccionar(cliente()); req('/api/clientes/1/guias').flush(pagina());
    f.actualizar(); const nombre = req('/api/clientes/1'); const guias = req('/api/clientes/1/guias'); f.actualizar();
    expect(nombre.cancelled).toBe(false); expect(guias.cancelled).toBe(false); mock.expectNone(r => r.url.startsWith('/api/'));
    nombre.flush(cliente()); guias.flush(pagina());
  });
  it('cancela la búsqueda de clientes anterior y no carga guías automáticamente', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.buscarClientes(); const vieja = req('/api/clientes'); f.nombreCliente = 'otra'; f.buscarClientes(); expect(vieja.cancelled).toBe(true); req('/api/clientes').flush([]); expect(f.clientes()).toEqual([]); mock.expectNone('/api/guias');
  });
  it('404 de número representa resultado vacío y permite actualizar', async () => {
    const h = await abrir(); const f = instancia(h); buscar(f).flush({}, { status: 404, statusText: 'Not Found' }); h.detectChanges(); expect(f.error()).toBe(''); expect(h.routeNativeElement?.textContent).toContain('No existe una guía');
    f.actualizar(); req('/api/guias').flush(guia()); req('/api/clientes/1').flush(cliente());
  });
  it('distingue vacío de guías por cliente y vacío de selector de clientes', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.buscarClientes(); req('/api/clientes').flush([]); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('No hay clientes');
    f.seleccionar(cliente()); req('/api/clientes/1/guias').flush(pagina([])); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('No hay guías en esta página');
  });
  it.each([0, 400, 403, 500, 503])('maneja HTTP %s sin datos ficticios ni cuerpos de error', async status => {
    const h = await abrir(); const f = instancia(h); const r = buscar(f);
    if (status === 0) r.error(new ProgressEvent('error')); else r.flush({ dato: 'privado-no-mostrar' }, { status, statusText: 'Error' });
    h.detectChanges(); expect(f.filas()).toEqual([]); expect(f.error()).not.toBe(''); expect(h.routeNativeElement?.textContent).not.toContain('privado-no-mostrar'); expect(h.routeNativeElement?.querySelector('table')).toBeNull();
    if (status !== 403) { f.cargar(true); req('/api/guias').flush(guia()); req('/api/clientes/1').flush(cliente()); }
    else expect(h.routeNativeElement?.textContent).not.toContain('Reintentar guías');
  });
  it('fallo del nombre no oculta la guía ni inventa el nombre; reintenta solo ese GET', async () => {
    const h = await abrir(); const f = instancia(h); buscar(f).flush(guia()); req('/api/clientes/1').flush({}, { status: 500, statusText: 'Error' }); h.detectChanges();
    expect(h.routeNativeElement?.querySelector('tbody')?.textContent).toContain('Cliente ID 1'); expect(f.filas().length).toBe(1);
    f.reintentarNombre(); req('/api/clientes/1').flush(cliente()); mock.expectNone('/api/guias');
  });
  it('rechaza contrato financiero inesperado o página de otro cliente', async () => {
    const h = await abrir(); const f = instancia(h); buscar(f).flush({ ...guia(), saldoPendiente: null }); expect(f.error()).not.toBe('');
    f.elegirModo('cliente'); f.seleccionar(cliente()); req('/api/clientes/1/guias').flush(pagina([guia('000012', 2)])); expect(f.filas()).toEqual([]); expect(f.error()).not.toBe('');
  });
  it('limpiar cancela el resultado pendiente y borra contexto sin hacer nuevas peticiones', async () => {
    const h = await abrir(); const f = instancia(h); const r = buscar(f); f.limpiar(); expect(r.cancelled).toBe(true); expect(f.consultado()).toBe(false); expect(f.numero).toBe(''); expect(TestBed.inject(GuiasService).recuperar().numero).toBe(''); mock.expectNone('/api/guias');
  });
  it('restaura búsqueda por número al volver sin guardar el resultado financiero', async () => {
    const h = await abrir(); buscar(instancia(h)).flush(guia()); req('/api/clientes/1').flush(cliente()); await h.navigateByUrl('/app/clientes'); req('/api/clientes').flush([]);
    await h.navigateByUrl('/app/guias'); req('/api/guias').flush(guia()); req('/api/clientes/1').flush(cliente()); expect(instancia(h).numero).toBe('000012');
  });
  it('restaura cliente y página con dos GET constantes, sin recorrer clientes', async () => {
    const api = TestBed.inject(GuiasService); api.recordar({ modo: 'cliente', numero: '', clienteId: 1, page: 2 }); const h = await abrir();
    req('/api/clientes/1').flush(cliente()); const r = req('/api/clientes/1/guias'); expect(r.request.params.get('page')).toBe('2'); r.flush(pagina([], 2)); expect(instancia(h).consulta().page).toBe(2); mock.expectNone('/api/clientes');
  });
  it('401 limpia resultados y contexto y redirige a Login', async () => {
    const h = await abrir(); const f = instancia(h); buscar(f).flush({}, { status: 401, statusText: 'Unauthorized' }); await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login'));
    expect(f.numero).toBe(''); expect(f.filas()).toEqual([]); expect(TestBed.inject(GuiasService).recuperar().numero).toBe('');
  });
  it('logout u otra pestaña borra cliente, selector, importes y cancela peticiones', async () => {
    const h = await abrir(); const f = instancia(h); f.elegirModo('cliente'); f.seleccionar(cliente()); req('/api/clientes/1/guias').flush(pagina()); f.nombreCliente = 'privado'; f.buscarClientes(); const pendiente = req('/api/clientes');
    usuario.set(null); cierre.next(); expect(pendiente.cancelled).toBe(true); expect(f.filas()).toEqual([]); expect(f.clientes()).toEqual([]); expect(f.cliente()).toBeNull(); expect(f.nombreCliente).toBe(''); expect(TestBed.inject(GuiasService).recuperar().clienteId).toBeNull();
  });
  it('destruir la pantalla cancela la consulta de nombre pendiente', async () => {
    const h = await abrir(); buscar(instancia(h)).flush(guia()); const pendiente = req('/api/clientes/1'); h.fixture.destroy(); expect(pendiente.cancelled).toBe(true);
  });
  it('abre y cierra navegación móvil hacia Guías para LECTOR', async () => {
    usuario.update(u => u ? { ...u, rol: 'LECTOR' } : null); const h = await abrir(); h.detectChanges(); const host = h.routeNativeElement!;
    host.querySelector<HTMLButtonElement>('.menu')!.click(); h.detectChanges(); expect(host.querySelector<HTMLDialogElement>('dialog')!.open).toBe(true);
    host.querySelector<HTMLAnchorElement>('dialog a[href="/app/guias"]')!.click(); await h.fixture.whenStable(); h.detectChanges(); expect(host.querySelector<HTMLDialogElement>('dialog')!.open).toBe(false); mock.expectNone('/api/guias');
  });
});
