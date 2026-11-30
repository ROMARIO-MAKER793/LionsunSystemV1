import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, it, expect } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { BodySecret } from './body-secret';
import { BodySecretService, leerBodySecret } from './body-secret.service';

const URL = '/api/admin/reportes/body-secret';
const datos = () => ({ codigo:'BODY_SECRET',nombre:'Body Secret',moneda:'PEN',consultadoEn:'2026-11-30T10:00:00Z',deudaTotal:100.45,
  empresas:[0,0.10,0.20,100.15].map((deudaPendiente,i)=>({clienteId:i+101,razonSocial:`Empresa ficticia ${i+1}`,documento:`2000000000${i+1}`,deudaPendiente,creditoDisponible:(i+1)*10})) });
const usuario = signal<Usuario|null>(null);
let http:HttpTestingController, cierre:Subject<void>;
beforeEach(()=>{
  usuario.set({id:1,nombre:'Ensayo',username:'fixture',rol:'ADMINISTRADOR',activo:true}); cierre = new Subject();
  TestBed.configureTestingModule({providers:[provideRouter(routes),provideHttpClient(withInterceptors([autenticacionInterceptor])),provideHttpClientTesting(),
    {provide:AutenticacionService,useValue:{usuario,estaAutenticado:()=>!!usuario(),restaurar:()=>of(!!usuario()),alCerrar:cierre,cabecerasCsrf:()=>({}),limpiar:()=>{usuario.set(null);cierre.next();}}}]});
  http = TestBed.inject(HttpTestingController);
});
afterEach(()=>http.verify());
async function abrir() {
  const h = await RouterTestingHarness.create('/app/reportes/body-secret');
  const f = h.fixture.debugElement.query(By.directive(BodySecret)).componentInstance as BodySecret;
  return {h,f};
}
it.each(['ADMINISTRADOR','LECTOR'] as const)('%s consulta un GET con sesión, cuatro empresas, deuda cero y créditos separados',async rol=>{
  usuario.update(u=>u?{...u,rol}:null);
  const {h,f}=await abrir(); const r=http.expectOne(URL);
  expect(r.request.method).toBe('GET'); expect(r.request.withCredentials).toBe(true);
  r.flush(JSON.stringify(datos())); h.detectChanges();
  expect(f.resumen()?.deudaTotal).toBe('100.45'); expect(f.resumen()?.empresas[0].deudaPendiente).toBe('0.00');
  const dom=h.routeNativeElement!; expect(dom.querySelectorAll('app-body-secret article')).toHaveLength(4);
  expect(dom.querySelector('a[href="/app/reportes/body-secret"]')).not.toBeNull();
  expect(dom.textContent).toContain('S/ 100.45'); expect(dom.textContent).toContain('S/ 40.00');
  expect(dom.querySelector('app-body-secret time')?.textContent).toContain('30/11/2026 05:00:00');
  for(const e of datos().empresas) { expect(dom.textContent).toContain(e.razonSocial); expect(dom.textContent).toContain(e.documento); expect(dom.querySelector(`a[href="/app/clientes/${e.clienteId}"]`)).not.toBeNull(); }
  expect(dom.querySelector('app-body-secret form')).toBeNull();
});
it('presenta carga accesible y evita actualización duplicada',async()=>{
  const {h,f}=await abrir(); h.detectChanges(); const dom=h.routeNativeElement!;
  expect(dom.querySelector('app-body-secret [role=status]')?.textContent).toContain('Consultando');
  expect(dom.querySelector('app-body-secret section')?.getAttribute('aria-busy')).toBe('true');
  expect((dom.querySelector('app-body-secret button') as HTMLButtonElement).disabled).toBe(true);
  f.actualizar(); http.expectOne(URL).flush(JSON.stringify(datos())); h.detectChanges();
  expect(dom.querySelectorAll('app-body-secret article h3[id]')).toHaveLength(4);
  for(const article of Array.from(dom.querySelectorAll('app-body-secret article'))) expect(article.getAttribute('aria-labelledby')).toBe(article.querySelector('h3')?.id);
});
it('actualizar descarta resultados antiguos y muestra el nuevo resumen',async()=>{
  const {f}=await abrir();http.expectOne(URL).flush(JSON.stringify(datos()));f.actualizar();expect(f.resumen()).toBeNull();
  const d=datos(); d.empresas[3].deudaPendiente=200.15;d.deudaTotal=200.45;http.expectOne(URL).flush(JSON.stringify(d));
  expect(f.resumen()?.deudaTotal).toBe('200.45');
});
it.each(['BODY_SECRET_NO_HABILITADO','BODY_SECRET_CONFIGURACION_INVALIDA'])('error %s no presenta tarjetas ni deuda inventada',async codigo=>{
  const {h,f}=await abrir();http.expectOne(URL).flush(JSON.stringify({codigo,mensaje:'valor del servidor no presentado'}),{status:503,statusText:'Unavailable'});h.detectChanges();
  expect(f.resumen()).toBeNull();expect(h.routeNativeElement?.querySelector('app-body-secret .total')).toBeNull();
  expect(h.routeNativeElement?.querySelector('app-body-secret [role=alert]')?.textContent).toContain('configuración');
  expect(h.routeNativeElement?.textContent).not.toContain('valor del servidor');
});
it.each([0,403,500,503])('fallo %s permite reintentar sin conservar datos',async status=>{
  const {f}=await abrir();const r=http.expectOne(URL);if(status===0)r.error(new ProgressEvent('error'));else r.flush('interno',{status,statusText:'Error'});
  expect(f.resumen()).toBeNull();expect(f.error()).not.toContain('interno');f.actualizar();http.expectOne(URL).flush(JSON.stringify(datos()));expect(f.resumen()).not.toBeNull();
});
it.each(['VENDEDOR'] as const)('%s no consulta y no tiene enlace al grupo',async rol=>{
  usuario.update(u=>u?{...u,rol}:null);const {h}=await abrir();h.detectChanges();http.expectNone(URL);
  expect(h.routeNativeElement?.querySelector('a[href="/app/reportes/body-secret"]')).toBeNull();
  TestBed.inject(BodySecretService).consultar().subscribe({error:e=>expect(e.status).toBe(403)});http.expectNone(URL);
});
it('sin sesión no emite solicitud',()=>{usuario.set(null);TestBed.inject(BodySecretService).consultar().subscribe({error:e=>expect(e.status).toBe(401)});http.expectNone(URL);});
it('logout cancela consulta y limpia datos',async()=>{const {f}=await abrir();const r=http.expectOne(URL);usuario.set(null);cierre.next();expect(r.cancelled).toBe(true);expect(f.resumen()).toBeNull();expect(f.cargando()).toBe(false);});
it('salir de la vista cancela lectura pendiente',async()=>{const {h}=await abrir();const r=http.expectOne(URL);await h.navigateByUrl('/login');expect(r.cancelled).toBe(true);});
it('mantiene centavos grandes exactos y comprueba total sin Number',()=>{
  const raw=JSON.stringify(datos()).replace('"deudaTotal":100.45','"deudaTotal":100000000000000000.29').replace('"deudaPendiente":100.15','"deudaPendiente":99999999999999999.99');
  expect(leerBodySecret(raw).deudaTotal).toBe('100000000000000000.29');
});
it.each(['miembro faltante','ID repetido','RUC repetido','total incorrecto','crédito negativo','RUC inválido','moneda incorrecta'])('rechaza respuesta parcial o incoherente: %s',caso=>{
  const d=datos();
  if(caso==='miembro faltante')d.empresas.pop();if(caso==='ID repetido')d.empresas[3].clienteId=d.empresas[0].clienteId;
  if(caso==='RUC repetido')d.empresas[3].documento=d.empresas[0].documento;if(caso==='total incorrecto')d.deudaTotal=0;
  if(caso==='crédito negativo')d.empresas[0].creditoDisponible=-1;if(caso==='RUC inválido')d.empresas[0].documento='xxx';if(caso==='moneda incorrecta')d.moneda='USD';
  expect(()=>leerBodySecret(JSON.stringify(d))).toThrow();
});
