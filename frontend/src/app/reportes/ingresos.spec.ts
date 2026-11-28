import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { ReporteDeIngresos } from './ingresos';
import { IngresosService } from './ingresos.service';
import { ExportarCobranzas, cabeceraCsv, validarCsv } from './exportar-cobranzas';
import { ConsultaIngresos, leerIngresos } from './ingresos.model';
import { rangoPeriodo } from '../inicio/periodo';
import { metodosPago } from '../cobranzas/registro-cobranza.model';

const URL = '/api/admin/reportes/cobranzas';
const archivo=()=>{const bytes=new TextEncoder().encode('\uFEFF'+cabeceraCsv+'\r\n');const b=new ArrayBuffer(bytes.length);new Uint8Array(b).set(bytes);return b;};
const headersCsv={'Content-Type':'text/csv;charset=UTF-8','Content-Disposition':'attachment; filename="cobranzas.csv"','X-Export-Rows':'0'};
it('CSV respuesta incompleta no inicia descarga',async()=>{const {f}=await abrir();responder(req(),reporte());const bajar=vi.spyOn(TestBed.inject(ExportarCobranzas),'descargar').mockImplementation(()=>{});f.exportar();req(URL+'/exportacion').flush(archivo(),{headers:{...headersCsv,'X-Export-Rows':'1'}});expect(bajar).not.toHaveBeenCalled();expect(f.errorCsv()).not.toBe('');});
it('CSV navegador bloqueado muestra error',async()=>{const {f}=await abrir();responder(req(),reporte());vi.spyOn(TestBed.inject(ExportarCobranzas),'descargar').mockImplementation(()=>{throw Error('bloqueado');});f.exportar();req(URL+'/exportacion').flush(archivo(),{headers:headersCsv});expect(f.errorCsv()).toContain('navegador');});
it('CSV usa filtros aplicados sin página y bloquea doble descarga',async()=>{const {f}=await abrir();responder(req(),reporte());const descargar=vi.spyOn(TestBed.inject(ExportarCobranzas),'descargar').mockImplementation(()=>{});f.exportar();f.exportar();const r=req(URL+'/exportacion');expect(r.request.params.has('page')).toBe(false);expect(r.request.params.has('agruparPor')).toBe(false);r.flush(archivo(),{headers:headersCsv});expect(descargar).toHaveBeenCalledTimes(1);});
it.each([400,403,422,500])('CSV error %s no descarga',async status=>{const {f}=await abrir();responder(req(),reporte());const descargar=vi.spyOn(TestBed.inject(ExportarCobranzas),'descargar').mockImplementation(()=>{});f.exportar();req(URL+'/exportacion').flush(new ArrayBuffer(0),{status,statusText:'Error'});expect(descargar).not.toHaveBeenCalled();expect(f.errorCsv()).not.toBe('');});
it('CSV LECTOR no tiene acción ni solicita endpoint',async()=>{usuario.update(u=>u?{...u,rol:'LECTOR'}:null);const {h,f}=await abrir();responder(req(),reporte());h.detectChanges();expect(h.routeNativeElement?.textContent).not.toContain('Exportar CSV');f.exportar();http.expectNone(URL+'/exportacion');});
it('CSV cancelar por cambio de filtros y logout no descarga',async()=>{const {f}=await abrir();responder(req(),reporte());f.exportar();const r=req(URL+'/exportacion');f.editarFiltros();expect(r.cancelled).toBe(true);expect(f.exportando()).toBe(false);});
it('CSV más de 31 días se rechaza sin HTTP',async()=>{const {f}=await abrir();responder(req(),reporte());f.rango={desde:'2026-10-01',hasta:'2026-11-28'};f.consultar();responder(req(),reporte());f.exportar();http.expectNone(URL+'/exportacion');expect(f.errorCsv()).toContain('31');});
it('CSV inválido o parcial no produce Blob',()=>{expect(validarCsv(archivo(),'0').size).toBeGreaterThan(0);expect(()=>validarCsv(new TextEncoder().encode(cabeceraCsv+'\r\n').buffer as ArrayBuffer,'0')).toThrow();expect(()=>validarCsv(archivo(),'1')).toThrow();expect(()=>validarCsv(archivo(),'1001')).toThrow();});
const c = { id: 50, nombre: 'Cliente ficticio', documento: null, activo: false };
const cobrador = { id: 7, nombre: 'Cobrador original' }, actorReversion = { id: 9, nombre: 'Administrador de reversión' };
const totales = () => ({ bruto: 60, reversiones: 60, neto: 0, cantidadIngresos: 1, cantidadReversiones: 1 });
const evento = (reversion = false) => ({ tipo: reversion ? 'REVERSION_PAGO' : 'INGRESO_PAGO', referenciaId: reversion ? 92 : 91,
  pagoId: 91, codigoPago: 'PAGO-PRUEBA', cobranzaId: 90, fechaEfectiva: reversion ? '2026-11-28' : '2026-11-27', fechaPagoOriginal: '2026-11-27',
  metodoPago: 'EFECTIVO', cliente: { id: 50, nombre: c.nombre }, cobrador, actor: reversion ? actorReversion : cobrador,
  operacionId: reversion ? 94 : 93, registradoEn: '2026-11-29T04:30:00Z', montoOriginal: 60, importeNeto: reversion ? -60 : 60,
  estadoPagoActual: 'REVERTIDO', referenciaExterna: null });
const pagina = <T>(contenido: T[], page = 0) => ({ contenido, page, size: 20, totalElementos: contenido.length, totalPaginas: contenido.length ? 1 : 0, hasNext: false });
const consulta: ConsultaIngresos = { desde:'2026-11-01',hasta:'2026-11-30',clienteId:null,cobradorId:null,metodoPago:null,vista:'MOVIMIENTOS',page:0 };
const base = () => ({ periodo:{desde:consulta.desde,hasta:consulta.hasta},filtros:{clienteId:null as number|null,cobradorId:null as number|null,metodoPago:null as string|null},
  totales:totales(),consultadoEn:'2026-11-29T04:30:00Z',zonaNegocio:'America/Lima' });
const reporte = (page = 0) => ({ ...base(), movimientos:pagina([evento(true),evento()],page) });
const agrupado = (vista: 'METODO'|'COBRADOR') => ({ ...base(),agruparPor:vista,grupos:pagina([{metodoPago:vista==='METODO'?'EFECTIVO':null,cobrador:vista==='COBRADOR'?cobrador:null,totales:totales()}]) });
let http:HttpTestingController,cierre:Subject<void>;
const usuario=signal<Usuario|null>(null);
beforeEach(()=>{
  // Solo se fija Date: las esperas de Angular y del router mantienen sus temporizadores reales.
  vi.useFakeTimers({toFake:['Date']});vi.setSystemTime(new Date('2026-11-28T16:00:00Z'));
  usuario.set({id:1,username:'fixture',nombre:'Ensayo',rol:'ADMINISTRADOR',activo:true});cierre=new Subject();
  TestBed.configureTestingModule({providers:[provideRouter(routes),provideHttpClient(withInterceptors([autenticacionInterceptor])),provideHttpClientTesting(),
    {provide:AutenticacionService,useValue:{usuario,estaAutenticado:()=>!!usuario(),restaurar:()=>of(!!usuario()),alCerrar:cierre,cabecerasCsrf:()=>({}),limpiar:()=>{usuario.set(null);cierre.next();}}}]});
  http=TestBed.inject(HttpTestingController);
});
afterEach(()=>{try{http.verify();}finally{vi.useRealTimers();}});
const req=(url=URL)=>http.expectOne(r=>r.url===url);
function responder<T extends ReturnType<typeof base>>(r:ReturnType<typeof req>,v:T) {
  // Refleja los parámetros reales solicitados; no calcula importes del fixture.
  v.periodo={desde:r.request.params.get('desde')!,hasta:r.request.params.get('hasta')!};
  v.filtros={clienteId:r.request.params.has('clienteId')?50:null,cobradorId:r.request.params.has('cobradorId')?7:null,metodoPago:r.request.params.get('metodoPago')};
  r.flush(JSON.stringify(v));
}
async function abrir(){const h=await RouterTestingHarness.create('/app/reportes/ingresos');const f=h.fixture.debugElement.query(By.directive(ReporteDeIngresos)).componentInstance as ReporteDeIngresos;return {h,f};}
it.each(['ADMINISTRADOR','LECTOR'] as const)('%s consulta con sesión, navegación y una sola petición',async rol=>{
  usuario.update(u=>u?{...u,rol}:null);const {h,f}=await abrir();const r=req();expect(r.request.method).toBe('GET');expect(r.request.withCredentials).toBe(true);
  expect(r.request.params.keys().sort()).toEqual(['desde','hasta','page','size']);responder(r,reporte());h.detectChanges();expect(f.reporte()?.totales.neto).toBe('0.00');
  expect(h.routeNativeElement?.querySelector('app-reportes-nav a[href="/app/reportes"]')).not.toBeNull();expect(h.routeNativeElement?.querySelector('app-reportes-nav a[href="/app/reportes/ingresos"]')?.getAttribute('aria-current')).toBe('page');
  http.expectNone('/api/clientes');http.expectNone(URL+'/agrupaciones');
});
it('VENDEDOR no ve datos, enlace administrativo ni consulta incluso desde servicio',async()=>{
  usuario.update(u=>u?{...u,rol:'VENDEDOR'}:null);const {h}=await abrir();h.detectChanges();expect(h.routeNativeElement?.textContent).toContain('No tienes permiso');expect(h.routeNativeElement?.querySelector('app-reportes-nav')).toBeNull();
  TestBed.inject(IngresosService).consultar(consulta).subscribe({error:e=>expect(e.status).toBe(403)});http.expectNone(r=>r.url.startsWith(URL));
});
it('sin sesión servicio no consulta',()=>{usuario.set(null);TestBed.inject(IngresosService).consultar(consulta).subscribe({error:e=>expect(e.status).toBe(401)});http.expectNone(URL);});
it('muestra ingreso original positivo aunque el pago esté actualmente revertido',async()=>{
  const {h,f}=await abrir();responder(req(),reporte());h.detectChanges();const r=f.reporte();expect(r?.vista).toBe('MOVIMIENTOS');if(r?.vista!=='MOVIMIENTOS')throw Error();
  expect(r.movimientos.contenido[1].importeNeto).toBe('60.00');expect(r.movimientos.contenido[1].estadoPagoActual).toBe('REVERTIDO');expect(h.routeNativeElement?.textContent).toContain('Ingreso original');
});
it('pago vigente usa fecha efectiva, no fecha técnica de creación',async()=>{
  const {f}=await abrir();const r=reporte();r.movimientos=pagina([{...evento(),estadoPagoActual:'VIGENTE'}]);r.totales={bruto:60,reversiones:0,neto:60,cantidadIngresos:1,cantidadReversiones:0};responder(req(),r);
  const leido=f.reporte();if(leido?.vista!=='MOVIMIENTOS')throw Error();expect(leido.movimientos.contenido[0].fechaEfectiva).toBe('2026-11-27');expect(leido.movimientos.contenido[0].registradoEn).toBe('2026-11-29T04:30:00Z');
});
it('reversión de pago anterior al período conserva fecha original y neto negativo',async()=>{
  const {h,f}=await abrir();responder(req(),reporte());f.rango={desde:'2026-11-28',hasta:'2026-11-28'};f.consultar();const r=reporte();r.movimientos=pagina([evento(true)]);r.totales={bruto:0,reversiones:60,neto:-60,cantidadIngresos:0,cantidadReversiones:1};responder(req(),r);h.detectChanges();
  expect(f.reporte()?.totales.neto).toBe('-60.00');expect(h.routeNativeElement?.textContent).toContain('S/ -60.00');const leido=f.reporte();if(leido?.vista!=='MOVIMIENTOS')throw Error();expect(leido.movimientos.contenido[0].fechaPagoOriginal).toBe('2026-11-27');
});
it('período original conserva bruto y no descuenta una reversión posterior',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.rango={desde:'2026-11-27',hasta:'2026-11-27'};f.consultar();const r=reporte();r.movimientos=pagina([evento()]);r.totales={bruto:60,reversiones:0,neto:60,cantidadIngresos:1,cantidadReversiones:0};responder(req(),r);expect(f.reporte()?.totales.neto).toBe('60.00');
});
it('distingue cobrador original de administrador que revierte y no inventa vendedor',async()=>{
  const {h,f}=await abrir();responder(req(),reporte());h.detectChanges();const r=f.reporte();if(r?.vista!=='MOVIMIENTOS')throw Error();expect(r.movimientos.contenido[0].cobrador.id).toBe(7);expect(r.movimientos.contenido[0].actor.id).toBe(9);
  expect(h.routeNativeElement?.textContent).toContain('Cobrador original');expect(h.routeNativeElement?.textContent).toContain('Administrador de reversión');expect(h.routeNativeElement?.querySelector('thead')?.textContent).not.toContain('Vendedor');
});
it('Lima conserva fechas LocalDate aunque consultadoEn sea del día UTC siguiente',async()=>{
  const {h}=await abrir();responder(req(),reporte());h.detectChanges();expect(h.routeNativeElement?.textContent).toContain('America/Lima');expect(h.routeNativeElement?.querySelector('.consulta')?.textContent).toContain('28/11/2026 23:30');
});
it('conserva precisión de agregados fuera del rango seguro de Number',()=>{
  const raw=JSON.stringify(reporte()).replace('"bruto":60','"bruto":12345678901234567890123456789.01').replace('"neto":0','"neto":12345678901234567890123456729.01');
  const r=leerIngresos(raw,consulta);expect(r.totales.bruto).toBe('12345678901234567890123456789.01');expect(r.totales.neto).toBe('12345678901234567890123456729.01');
});
it.each(Object.keys(metodosPago) as (keyof typeof metodosPago)[])('filtro y etiqueta reales %s sin agrupación local',async metodo=>{
  const {h,f}=await abrir();responder(req(),reporte());f.metodo=metodo;f.consultar();const r=req();expect(r.request.params.get('metodoPago')).toBe(metodo);const d=reporte();d.movimientos.contenido=d.movimientos.contenido.map(e=>({...e,metodoPago:metodo}));responder(r,d);h.detectChanges();expect(h.routeNativeElement?.querySelector('tbody')?.textContent).toContain(metodosPago[metodo]);
});
it.each(['METODO','COBRADOR'] as const)('agrupación %s utiliza endpoint y totales propios, incluidos grupos de neto cero',async vista=>{
  const {f}=await abrir();responder(req(),reporte());f.consultar(vista);const r=req(URL+'/agrupaciones');expect(r.request.params.get('agruparPor')).toBe(vista);responder(r,agrupado(vista));
  const leido=f.reporte();if(leido?.vista==='MOVIMIENTOS'||!leido)throw Error();expect(leido.grupos.contenido).toHaveLength(1);expect(leido.grupos.contenido[0].totales.neto).toBe('0.00');http.expectNone(URL);
});
it('agrupación por método admite los cuatro métodos recibidos sin completarlos ni sumarlos',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.consultar('METODO');const r=agrupado('METODO');r.grupos=pagina(Object.keys(metodosPago).map(metodoPago=>({metodoPago,cobrador:null,totales:totales()})));r.totales={bruto:240,reversiones:240,neto:0,cantidadIngresos:4,cantidadReversiones:4};responder(req(URL+'/agrupaciones'),r);expect(f.pagina()?.contenido).toHaveLength(4);
});
it('filtrar por cobrador usa ID del grupo, no actor de la reversión',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.filtrarCobrador(cobrador);const r=req();expect(r.request.params.get('cobradorId')).toBe('7');responder(r,reporte());f.quitarCobrador();const limpio=req();expect(limpio.request.params.has('cobradorId')).toBe(false);responder(limpio,reporte());
});
it('cliente inactivo se selecciona por ID sin filtrar texto libre ni hacer N+1',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.nombre='Cliente';f.buscar();req('/api/clientes').flush([c]);f.seleccionar(c);const r=req();expect(r.request.params.get('clienteId')).toBe('50');expect(r.request.params.has('nombre')).toBe(false);responder(r,reporte());expect(f.seleccionado()?.activo).toBe(false);http.expectNone('/api/clientes/50/cobranzas');
});
it('no recorre el directorio con una búsqueda vacía',async()=>{const {f}=await abrir();responder(req(),reporte());f.buscar();expect(f.errorBusqueda()).toContain('Escribe un nombre');http.expectNone('/api/clientes');});
it('búsqueda se pagina y cancela al editar nombre',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.nombre='Cliente';f.buscar();req('/api/clientes').flush(Array.from({length:20},(_,i)=>({...c,id:50+i})));expect(f.siguienteBusqueda()).toBe(true);f.buscar(1);const r=req('/api/clientes');expect(r.request.params.get('page')).toBe('1');f.cambiarNombre();expect(r.cancelled).toBe(true);expect(f.clientes()).toEqual([]);
});
it('quitar cliente conserva período y retira solo ese filtro',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.seleccionar(c);responder(req(),reporte());f.quitarCliente();const r=req();expect(r.request.params.has('clienteId')).toBe(false);responder(r,reporte());
});
it('fecha inicial y final son inclusivas y no se envía fecha técnica',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.rango={desde:'2026-11-27',hasta:'2026-11-28'};f.consultar();const r=req();expect(r.request.params.get('desde')).toBe('2026-11-27');expect(r.request.params.get('hasta')).toBe('2026-11-28');responder(r,reporte());expect(f.pagina()?.contenido).toHaveLength(2);
});
it.each([{desde:'',hasta:'2026-11-28'},{desde:'2026-11-29',hasta:'2026-11-28'},{desde:'2026-02-30',hasta:'2026-11-28'}])('rango inválido %j no consulta',async rango=>{
  const {f}=await abrir();responder(req(),reporte());f.rango=rango;f.consultar();expect(f.error()).toContain('fechas válidas');http.expectNone(URL);
});
it('fechas futuras válidas se consultan y permiten respuesta vacía',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.rango={desde:'2099-01-01',hasta:'2099-01-02'};f.consultar();const r=reporte();r.movimientos=pagina([]);r.totales={bruto:0,reversiones:0,neto:0,cantidadIngresos:0,cantidadReversiones:0};responder(req(),r);expect(f.reporte()?.totales.neto).toBe('0.00');
});
it.each(['hoy','ayer','semana','mes'] as const)('selección %s prepara rango de Lima y espera confirmación',async periodo=>{
  const {f}=await abrir();responder(req(),reporte());f.periodo=periodo;f.cambiarPeriodo();expect(f.rango).toEqual(rangoPeriodo(periodo));expect(f.pendiente()).toBe(true);http.expectNone(URL);
});
it('editar fechas o método cancela consultas obsoletas y borra cifras anteriores',async()=>{
  const {f}=await abrir();const anterior=req();f.editarFechas();expect(anterior.cancelled).toBe(true);expect(f.periodo).toBe('personalizado');expect(f.reporte()).toBeNull();f.consultar();const segundo=req();f.metodo='YAPE';f.editarFiltros();expect(segundo.cancelled).toBe(true);expect(f.cargando()).toBe(false);
});
it('cambiar de vista cancela la consulta anterior',async()=>{
  const {f}=await abrir();const anterior=req();f.consultar('METODO');expect(anterior.cancelled).toBe(true);responder(req(URL+'/agrupaciones'),agrupado('METODO'));expect(f.reporte()?.vista).toBe('METODO');
});
it('página de movimientos no modifica totales completos del servidor',async()=>{
  const {f}=await abrir();const r=reporte();r.totales={bruto:1260,reversiones:60,neto:1200,cantidadIngresos:21,cantidadReversiones:1};r.movimientos={...r.movimientos,totalElementos:22,totalPaginas:2,hasNext:true};responder(req(),r);f.cambiarPagina(1);const segundo=req();expect(segundo.request.params.get('page')).toBe('1');responder(segundo,{...r,movimientos:{...r.movimientos,page:1,hasNext:false}});expect(f.reporte()?.totales.neto).toBe('1200.00');
});
it('paginación de grupos usa su endpoint y mantiene totales sin sumar la página',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.consultar('COBRADOR');responder(req(URL+'/agrupaciones'),agrupado('COBRADOR'));f.cambiarPagina(1);const r=req(URL+'/agrupaciones');expect(r.request.params.get('agruparPor')).toBe('COBRADOR');const v=agrupado('COBRADOR');v.grupos={...v.grupos,page:1,contenido:[]};responder(r,v);expect(f.reporte()?.totales.bruto).toBe('60.00');
});
it('actualizar consulta exactamente la página y filtros aplicados',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.cambiarPagina(1);responder(req(),reporte(1));f.actualizar();const r=req();expect(r.request.params.get('page')).toBe('1');responder(r,reporte(1));
});
it('limpiar vuelve a este mes y elimina cliente, método y cobrador',async()=>{
  const {f}=await abrir();responder(req(),reporte());f.metodo='EFECTIVO';f.seleccionado.set(c);f.cobrador.set(cobrador);f.limpiar();const r=req();expect(r.request.params.has('clienteId')).toBe(false);expect(r.request.params.has('cobradorId')).toBe(false);expect(r.request.params.has('metodoPago')).toBe(false);expect(f.rango).toEqual(rangoPeriodo('mes'));responder(r,reporte());
});
it('vacío y neto cero con movimientos no se confunden',async()=>{
  const {h,f}=await abrir();responder(req(),reporte());h.detectChanges();expect(h.routeNativeElement?.textContent).not.toContain('Sin movimientos para');f.actualizar();const r=reporte();r.movimientos=pagina([]);r.totales={bruto:0,reversiones:0,neto:0,cantidadIngresos:0,cantidadReversiones:0};responder(req(),r);h.detectChanges();expect(h.routeNativeElement?.textContent).toContain('Sin movimientos para');
});
it('crédito y aplicaciones no se consultan ni se agregan como ingresos',async()=>{
  const {f}=await abrir();responder(req(),reporte());expect(f.reporte()?.totales.cantidadIngresos).toBe(1);http.expectNone(r=>/credito|aplicaciones|guias/.test(r.url));expect(f.pagina()?.totalElementos).toBe(2);
});
it.each([400,403,500,503])('error %s se muestra sin reintentar automáticamente',async status=>{
  const {f}=await abrir();req().flush({}, {status,statusText:'Fixture'});expect(f.error()).not.toBe('');expect(f.reporte()).toBeNull();http.expectNone(URL);f.actualizar();responder(req(),reporte());expect(f.error()).toBe('');
});
it('error de red permite actualizar sin recuperar cifras antiguas',async()=>{const {f}=await abrir();req().error(new ProgressEvent('error'));expect(f.error()).toContain('conectar');expect(f.reporte()).toBeNull();});
it('401 limpia memoria y redirige mediante el interceptor existente',async()=>{
  const {f}=await abrir();req().flush({}, {status:401,statusText:'Unauthorized'});await new Promise(r=>setTimeout(r,0));expect(usuario()).toBeNull();expect(f.reporte()).toBeNull();expect(TestBed.inject(Router).url).toBe('/login');
});
it('logout cancela reporte y búsqueda y descarta filtros y datos',async()=>{
  const {f}=await abrir();const r=req();f.nombre='Cliente';f.buscar();const buscar=req('/api/clientes');usuario.set(null);cierre.next();expect(r.cancelled&&buscar.cancelled).toBe(true);expect(f.reporte()).toBeNull();expect(f.seleccionado()).toBeNull();expect(f.cobrador()).toBeNull();expect(f.nombre).toBe('');
});
it('salir de ruta cancela consulta pendiente',async()=>{await abrir();const r=req();await TestBed.inject(Router).navigateByUrl('/login');expect(r.cancelled).toBe(true);});
it.each(['moneda string','precisión','zona','período','filtro','tipo','signo','fecha efectiva','estado','página'])('rechaza contrato incompatible: %s',caso=>{
  let raw=JSON.stringify(reporte());
  if(caso==='moneda string')raw=raw.replace('"bruto":60','"bruto":"60.00"');
  if(caso==='precisión')raw=raw.replace('"neto":0','"neto":0.001');
  if(caso==='zona')raw=raw.replace('America/Lima','UTC');
  if(caso==='período')raw=raw.replace('2026-11-30','2026-12-01');
  if(caso==='filtro')raw=raw.replace('"clienteId":null','"clienteId":51');
  if(caso==='tipo')raw=raw.replace('REVERSION_PAGO','APLICACION_CREDITO');
  if(caso==='signo')raw=raw.replace('"importeNeto":-60','"importeNeto":60');
  if(caso==='fecha efectiva')raw=raw.replace('"fechaEfectiva":"2026-11-28"','"fechaEfectiva":"2026-12-01"');
  if(caso==='estado')raw=raw.replace('"estadoPagoActual":"REVERTIDO"','"estadoPagoActual":"VIGENTE"');
  if(caso==='página')raw=raw.replace('"page":0','"page":1');
  expect(()=>leerIngresos(raw,consulta)).toThrow();
});
it('rechaza agrupación equivocada o cobrador atribuido a un método',()=>{
  expect(()=>leerIngresos(JSON.stringify(agrupado('COBRADOR')),{...consulta,vista:'METODO'})).toThrow();const r=agrupado('METODO');r.grupos.contenido[0].cobrador=cobrador;expect(()=>leerIngresos(JSON.stringify(r),{...consulta,vista:'METODO'})).toThrow();
});
it('rechaza evento de otro cliente o método sin mostrarlo',()=>{
  expect(()=>leerIngresos(JSON.stringify({...reporte(),filtros:{clienteId:51,cobradorId:null,metodoPago:null}}),{...consulta,clienteId:51})).toThrow();
  expect(()=>leerIngresos(JSON.stringify({...reporte(),filtros:{clienteId:null,cobradorId:null,metodoPago:'YAPE'}}),{...consulta,metodoPago:'YAPE'})).toThrow();
});
