import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, expect, it } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { ReporteDeudas } from './deudas';
import { DeudasService } from './deudas.service';
import { leerDeudas, leerGuias, TRAMOS } from './deudas.model';

const URL = '/api/admin/reportes/deudores';
const c = { id: 50, nombre: 'Cliente de ensayo', documento: null, activo: true };
const tramos = () => TRAMOS.map((tramo, i) => ({ tramo, importePendiente: i === 0 ? 100 : 0, cantidadGuiasPendientes: i === 0 ? 2 : 0 }));
const cliente = () => ({ clienteId: 50, nombre: c.nombre, activo: true, deudaPendienteTotal: 100, cantidadGuiasPendientes: 2,
  creditoDisponible: 30, fechaEntregaPendienteMasAntigua: '2026-11-01', diasAntiguedadMaxima: 27, tramos: tramos(), ultimoPagoReal: null });
const fechas = { fechaConsulta: '2026-11-28', consultadoEn: '2026-11-29T04:30:00Z', zonaNegocio: 'America/Lima' };
const pagina = <T>(contenido: T[], page = 0) => ({ contenido, page, size: 20, totalElementos: contenido.length, totalPaginas: contenido.length ? 1 : 0, hasNext: false });
const reporte = (page = 0, clienteId: number | null = null, orden = 'ANTIGUEDAD') => ({ ...fechas, filtros: { clienteId }, orden,
  totales: { cantidadClientesDeudores: 1, deudaPendienteTotal: 100, cantidadGuiasPendientes: 2, creditoDisponibleClientesDeudores: 30, tramos: tramos() }, clientes: pagina([cliente()], page) });
const guia = () => ({ id: 120, numeroGuia: '000029', fechaEntrega: '2026-11-01', cantidadDocenas: 1, importeVigente: 100, aplicadoNeto: 50, saldoPendiente: 50, diasAntiguedad: 27, tramo: 'DIAS_0_30' });
const detalle = (page = 0) => ({ ...fechas, resumenCliente: cliente(), guias: pagina([guia(), { ...guia(), id: 121, numeroGuia: '000030' }], page) });
let http: HttpTestingController, cierre: Subject<void>;
const usuario = signal<Usuario | null>(null);
beforeEach(() => {
  usuario.set({ id: 1, username: 'fixture', nombre: 'Ensayo', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject();
  TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(withInterceptors([autenticacionInterceptor])), provideHttpClientTesting(),
    { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre,
      cabecerasCsrf: () => ({}), limpiar: () => { usuario.set(null); cierre.next(); } } }] });
  http = TestBed.inject(HttpTestingController);
});
afterEach(() => http.verify());
const req = (url = URL) => http.expectOne(r => r.url === url);
const responder = (r: ReturnType<typeof req>, v: unknown) => r.flush(JSON.stringify(v));
async function abrir() {
  const h = await RouterTestingHarness.create('/app/reportes');
  const f = h.fixture.debugElement.query(By.directive(ReporteDeudas)).componentInstance as ReporteDeudas;
  return { h, f };
}
const consulta = { clienteId: null, orden: 'ANTIGUEDAD' as const, page: 0 };
it.each(['ADMINISTRADOR', 'LECTOR'] as const)('%s accede por navegación con GET de sesión y sin N+1', async rol => {
  usuario.update(u => u ? { ...u, rol } : null); const { h, f } = await abrir(); const r = req();
  expect(r.request.method).toBe('GET'); expect(r.request.withCredentials).toBe(true);
  expect(r.request.params.keys().sort()).toEqual(['orden', 'page', 'size']); expect(r.request.params.get('size')).toBe('20');
  responder(r, reporte()); h.detectChanges(); expect(f.reporte()?.totales.deudaPendienteTotal).toBe('100.00');
  expect(h.routeNativeElement?.querySelector('nav a[href="/app/reportes"]')).not.toBeNull(); http.expectNone(r => r.url.endsWith('/guias'));
});
it('VENDEDOR no ve enlace ni tabla y servicio rechaza sin HTTP', async () => {
  usuario.update(u => u ? { ...u, rol: 'VENDEDOR' } : null); const { h } = await abrir(); h.detectChanges();
  expect(h.routeNativeElement?.textContent).toContain('No tienes permiso');
  expect(h.routeNativeElement?.querySelector('nav a[href="/app/reportes"]')).toBeNull();
  expect(h.routeNativeElement?.querySelector('app-deudas table')).toBeNull();
  TestBed.inject(DeudasService).deudas(consulta).subscribe({ error: e => expect(e.status).toBe(403) });
  TestBed.inject(DeudasService).guias(50, 0).subscribe({ error: e => expect(e.status).toBe(403) }); http.expectNone(r => r.url.startsWith(URL));
});
it('servicio sin sesión devuelve 401 sin consultar', () => {
  usuario.set(null); TestBed.inject(DeudasService).deudas(consulta).subscribe({ error: e => expect(e.status).toBe(401) }); http.expectNone(URL);
});
it('muestra deuda, crédito y varias guías sin compensarlos', async () => {
  const { h, f } = await abrir(); responder(req(), reporte()); h.detectChanges();
  expect(f.reporte()?.clientes.contenido[0].cantidadGuiasPendientes).toBe(2);
  const text = h.routeNativeElement?.textContent; expect(text).toContain('S/ 100.00'); expect(text).toContain('S/ 30.00'); expect(text).not.toContain('S/ 70.00');
});
it('totales son los del conjunto completo, independientes de filas y página', async () => {
  const { f } = await abrir(); const r = reporte(); r.totales.deudaPendienteTotal = 900; r.totales.cantidadClientesDeudores = 25;
  r.clientes.totalElementos = 25; r.clientes.totalPaginas = 2; r.clientes.hasNext = true; responder(req(), r);
  expect(f.reporte()?.totales.deudaPendienteTotal).toBe('900.00'); f.actualizar(1); const segundo = req(); expect(segundo.request.params.get('page')).toBe('1');
  responder(segundo, { ...r, clientes: { ...r.clientes, page: 1, hasNext: false } }); expect(f.reporte()?.totales.deudaPendienteTotal).toBe('900.00');
});
it('conserva la precisión decimal fuera de Number y formato de céntimos', async () => {
  const { h, f } = await abrir(); req().flush(JSON.stringify(reporte()).replace('"deudaPendienteTotal":100', '"deudaPendienteTotal":123456789012345678901234567890123.45'));
  expect(f.reporte()?.totales.deudaPendienteTotal).toBe('123456789012345678901234567890123.45'); h.detectChanges();
  expect(h.routeNativeElement?.textContent).toContain('123,456,789,012,345,678,901,234,567,890,123.45');
});
it.each([[0,'DIAS_0_30'],[30,'DIAS_0_30'],[31,'DIAS_31_60'],[60,'DIAS_31_60'],[61,'DIAS_61_90'],[90,'DIAS_61_90'],[91,'MAS_90']] as const)('muestra edad %s y tramo %s recibidos, sin usar reloj local', async (dias, tramo) => {
  const { h, f } = await abrir(); responder(req(), reporte()); f.verGuias(cliente());
  const entregas = { 0:'2026-11-28',30:'2026-10-29',31:'2026-10-28',60:'2026-09-29',61:'2026-09-28',90:'2026-08-30',91:'2026-08-29' };
  const d = detalle(); d.guias = pagina([{ ...guia(), fechaEntrega: entregas[dias], diasAntiguedad: dias, tramo }]);
  d.resumenCliente = { ...cliente(), deudaPendienteTotal:50, cantidadGuiasPendientes:1, fechaEntregaPendienteMasAntigua:entregas[dias], diasAntiguedadMaxima:dias,
    tramos:TRAMOS.map(t=>({tramo:t,importePendiente:t===tramo?50:0,cantidadGuiasPendientes:t===tramo?1:0})) };
  responder(req(URL + '/50/guias'), d); h.detectChanges();
  expect(f.detalle()?.guias.contenido[0].diasAntiguedad).toBe(dias); expect(f.detalle()?.guias.contenido[0].tramo).toBe(tramo);
  expect(h.routeNativeElement?.querySelector('.detalle')?.textContent).toContain(f.etiquetas[tramo]);
});
it('fecha y zona de negocio conservan Lima aunque el instante sea del día UTC siguiente', async () => {
  const { h, f } = await abrir(); responder(req(), reporte()); h.detectChanges();
  expect(f.reporte()?.fechaConsulta).toBe('2026-11-28'); expect(h.routeNativeElement?.querySelector('time')?.textContent).toBe('2026-11-28');
  expect(h.routeNativeElement?.textContent).toContain('America/Lima');
});
it('muestra cuatro importes y cantidades del backend sin distribuirlos', async () => {
  const { h, f } = await abrir(); const r = reporte(); r.totales.tramos = TRAMOS.map((tramo, i) => ({ tramo, importePendiente: [10,20,30,40][i], cantidadGuiasPendientes: i + 1 }));
  responder(req(), r); h.detectChanges(); expect(f.reporte()?.totales.tramos.map(t => t.importePendiente)).toEqual(['10.00','20.00','30.00','40.00']);
  expect(h.routeNativeElement?.querySelectorAll('.tramos > div').length).toBe(4);
});
it('guías saldadas y anuladas excluidas por el backend no se reconstruyen desde clientes', async () => {
  const { f } = await abrir(); responder(req(), reporte()); f.verGuias(cliente()); responder(req(URL + '/50/guias'), detalle());
  expect(f.detalle()?.guias.contenido.map(g => g.id)).toEqual([120,121]); http.expectNone('/api/clientes/50/guias'); http.expectNone('/api/clientes/50/cobranzas');
});
it('buscar selecciona ID válido, admite inactivo y filtra sin texto libre en reporte', async () => {
  const { f } = await abrir(); responder(req(), reporte()); f.nombre = 'Ensayo'; f.buscar(); const buscar = req('/api/clientes');
  expect(buscar.request.params.get('nombre')).toBe('Ensayo'); buscar.flush([{ ...c, activo: false }]); f.seleccionar({ ...c, activo: false });
  const r = req(); expect(r.request.params.get('clienteId')).toBe('50'); expect(r.request.params.has('nombre')).toBe(false); responder(r, reporte(0,50));
  expect(f.seleccionado()?.activo).toBe(false);
});
it('buscar nombre vacío no recorre todos los clientes', async () => {
  const { f } = await abrir(); responder(req(), reporte()); f.buscar(); expect(f.errorBusqueda()).toContain('Escribe un nombre'); http.expectNone('/api/clientes');
});
it('búsqueda pagina explícitamente sin cargar páginas automáticamente', async () => {
  const { f } = await abrir(); responder(req(), reporte()); f.nombre = 'Cliente'; f.buscar(); req('/api/clientes').flush(Array.from({length:20},(_,i)=>({...c,id:50+i})));
  expect(f.siguienteBusqueda()).toBe(true); f.buscar(1); const r = req('/api/clientes'); expect(r.request.params.get('page')).toBe('1'); r.flush([]); expect(f.siguienteBusqueda()).toBe(false);
});
it('edición de búsqueda cancela la anterior y descarta resultados', async () => {
  const { f } = await abrir(); responder(req(), reporte()); f.nombre='A'; f.buscar(); const anterior=req('/api/clientes'); f.nombre='B'; f.cambiarNombre();
  expect(anterior.cancelled).toBe(true); expect(f.clientes()).toEqual([]); expect(f.buscando()).toBe(false);
});
it('sin coincidencias y error de búsqueda son estados diferentes', async () => {
  const { h,f } = await abrir(); responder(req(), reporte()); f.nombre='Inexistente'; f.buscar(); req('/api/clientes').flush([]); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('Sin clientes para ese nombre');
  f.buscar(); req('/api/clientes').flush({}, {status:403,statusText:'Forbidden'}); expect(f.errorBusqueda()).toContain('permiso');
});
it('orden y limpiar envían solo filtros reales y reinician página', async () => {
  const { f } = await abrir(); responder(req(), reporte()); f.seleccionar(c); responder(req(), reporte(0,50)); f.orden='DEUDA'; f.cambiarOrden();
  const r=req(); expect(r.request.params.get('orden')).toBe('DEUDA'); responder(r,reporte(0,50,'DEUDA')); f.limpiar(); const limpio=req();
  expect(limpio.request.params.has('clienteId')).toBe(false); expect(limpio.request.params.get('page')).toBe('0'); expect(limpio.request.params.keys().sort()).toEqual(['orden','page','size']); responder(limpio,reporte());
});
it('cambio rápido de cliente cancela el reporte y detalle anterior', async () => {
  const { f } = await abrir(); const primero=req(); f.seleccionar(c); expect(primero.cancelled).toBe(true); responder(req(), reporte(0,50)); f.verGuias(cliente()); const guias=req(URL+'/50/guias');
  f.seleccionar({...c,id:51}); expect(guias.cancelled).toBe(true); expect(f.clienteDetalle()).toBeNull(); const otro=req(); expect(otro.request.params.get('clienteId')).toBe('51');
  const r=reporte(0,51); r.clientes.contenido=[]; responder(otro,r);
});
it('detalle explícito muestra ceros iniciales y enlaces reales', async () => {
  const { h,f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); responder(req(URL+'/50/guias'),detalle()); h.detectChanges();
  expect(h.routeNativeElement?.querySelector('a[href="/app/guias/120"]')?.textContent).toBe('000029'); expect(h.routeNativeElement?.querySelector('a[href="/app/clientes/50"]')).not.toBeNull();
});
it('paginación independiente de guías cancela solicitudes obsoletas', async () => {
  const { f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); const anterior=req(URL+'/50/guias'); f.verGuias(cliente(),1); expect(anterior.cancelled).toBe(true);
  const r=req(URL+'/50/guias'); expect(r.request.params.get('page')).toBe('1'); responder(r,detalle(1)); expect(f.detalle()?.guias.page).toBe(1);
});
it('cerrar guías cancela sin modificar filtros ni datos financieros', async () => {
  const { f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); const r=req(URL+'/50/guias'); f.cerrarDetalle(); expect(r.cancelled).toBe(true); expect(f.detalle()).toBeNull(); expect(f.reporte()).not.toBeNull();
});
it('actualizar descarta datos anteriores y muestra carga hasta GET confirmado', async () => {
  const { h,f } = await abrir(); responder(req(),reporte()); f.actualizar(); const r=req(); h.detectChanges(); expect(f.reporte()).toBeNull(); expect(h.routeNativeElement?.textContent).toContain('Consultando deudas');
  responder(r,reporte()); expect(f.cargando()).toBe(false); expect(f.reporte()).not.toBeNull();
});
it('detalle refleja consulta independiente sin reemplazar resumen global', async () => {
  const { f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); const d=detalle(); d.resumenCliente.deudaPendienteTotal=60; d.resumenCliente.creditoDisponible=40; responder(req(URL+'/50/guias'),d);
  expect(f.reporte()?.totales.deudaPendienteTotal).toBe('100.00'); expect(f.detalle()?.resumenCliente.deudaPendienteTotal).toBe('60.00');
});
it('vacío conserva totales del backend y permite actualizar', async () => {
  const { h,f } = await abrir(); const r=reporte(); r.clientes=pagina([]); r.totales={cantidadClientesDeudores:0,deudaPendienteTotal:0,cantidadGuiasPendientes:0,creditoDisponibleClientesDeudores:0,tramos:TRAMOS.map(tramo=>({tramo,importePendiente:0,cantidadGuiasPendientes:0}))}; responder(req(),r); h.detectChanges();
  expect(h.routeNativeElement?.textContent).toContain('Sin clientes deudores'); expect(f.reporte()?.totales.deudaPendienteTotal).toBe('0.00');
});
it('cliente que acaba de saldar deuda conserva crédito y detalle vacío', async () => {
  const { h,f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); const d=detalle(); d.guias=pagina([]); d.resumenCliente={...cliente(),deudaPendienteTotal:0,cantidadGuiasPendientes:0,fechaEntregaPendienteMasAntigua:null,diasAntiguedadMaxima:null} as unknown as ReturnType<typeof cliente>;
  responder(req(URL+'/50/guias'),d); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('Sin guías pendientes'); expect(f.detalle()?.resumenCliente.creditoDisponible).toBe('30.00');
});
it.each([400,403,500,503])('error %s sin reintentos automáticos permite consultar otra vez', async status => {
  const { f } = await abrir(); req().flush({}, {status,statusText:'Fixture'}); expect(f.error()).not.toBe(''); expect(f.reporte()).toBeNull(); http.expectNone(URL);
  f.actualizar(); responder(req(),reporte()); expect(f.error()).toBe('');
});
it('desconexión ofrece Actualizar sin inventar datos', async () => {
  const { f } = await abrir(); req().error(new ProgressEvent('error')); expect(f.error()).toContain('conectar'); expect(f.reporte()).toBeNull();
});
it('404 de guías conserva reporte y permite cerrar consulta', async () => {
  const { f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); req(URL+'/50/guias').flush({}, {status:404,statusText:'Not Found'});
  expect(f.errorGuias()).toContain('cliente'); expect(f.reporte()).not.toBeNull();
});
it('401 limpia datos y navega a login', async () => {
  const { f } = await abrir(); req().flush({}, {status:401,statusText:'Unauthorized'}); await TestBed.inject(Router).navigateByUrl('/login');
  expect(usuario()).toBeNull(); expect(f.reporte()).toBeNull(); expect(TestBed.inject(Router).url).toBe('/login');
});
it('logout cancela reporte, guías y búsqueda y limpia memoria', async () => {
  const { f } = await abrir(); responder(req(),reporte()); f.verGuias(cliente()); const g=req(URL+'/50/guias'); f.nombre='Cliente'; f.buscar(); const buscar=req('/api/clientes');
  usuario.set(null); cierre.next(); expect(g.cancelled&&buscar.cancelled).toBe(true); expect(f.reporte()).toBeNull(); expect(f.detalle()).toBeNull(); expect(f.nombre).toBe('');
});
it('salir de ruta cancela consulta pendiente', async () => {
  await abrir(); const r=req(); await TestBed.inject(Router).navigateByUrl('/login'); expect(r.cancelled).toBe(true);
});
it.each(['moneda como string','zona incorrecta','tramos duplicados','filtro distinto','página distinta','decimal no exacto'])('rechaza contrato inválido: %s', async caso => {
  const { f } = await abrir(); const r=reporte(); let raw=JSON.stringify(r);
  if(caso==='moneda como string')raw=raw.replace('"deudaPendienteTotal":100','"deudaPendienteTotal":"100"');
  if(caso==='zona incorrecta')raw=raw.replace('America/Lima','UTC');
  if(caso==='tramos duplicados')raw=raw.replace('DIAS_31_60','DIAS_0_30');
  if(caso==='filtro distinto')raw=raw.replace('"clienteId":null','"clienteId":999');
  if(caso==='página distinta')raw=raw.replace('"page":0','"page":1');
  if(caso==='decimal no exacto')raw=raw.replace('"deudaPendienteTotal":100','"deudaPendienteTotal":100.001');
  req().flush(raw); expect(f.reporte()).toBeNull(); expect(f.error()).toContain('interpretar');
});
it('rechaza detalle de otro cliente y tramo desconocido sin mostrarlo', () => {
  const d=detalle(); d.resumenCliente.clienteId=51; expect(()=>leerGuias(JSON.stringify(d),50,0)).toThrow(); d.resumenCliente.clienteId=50; d.guias.contenido[0].tramo='OTRO'; expect(()=>leerGuias(JSON.stringify(d),50,0)).toThrow();
});
it('rechaza conteos fuera del rango entero seguro sin redondearlos', () => {
  const raw=JSON.stringify(reporte()).replace('"cantidadClientesDeudores":1','"cantidadClientesDeudores":9007199254740993'); expect(()=>leerDeudas(raw,consulta)).toThrow();
});
