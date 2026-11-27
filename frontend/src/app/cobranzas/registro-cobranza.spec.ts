import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { routes } from '../app.routes';
import { AutenticacionService, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { cobranzasCsrfInterceptor } from './cobranzas-csrf.interceptor';
import { RegistroCobranzaService } from './registro-cobranza.service';
import { RegistroDeCobranza } from './registro-cobranza';
import { MetodoPago, RegistroCobranza, jsonCobranza, leerReciboCobranza } from './registro-cobranza.model';
import { fechaLima } from '../inicio/periodo';

const cliente = { id: 50, nombre: 'UX052 cliente ficticio', documento: null, activo: true };
const guia = { id: 120, clienteId: 50, numeroGuia: '000029', estado: 'VIGENTE', fechaEntrega: '2026-01-01', importeVigente: 100, saldoPendiente: 100 };
const datos = (): RegistroCobranza => ({ clienteId: 50, monto: '80.00', metodoPago: 'EFECTIVO', fechaPago: fechaLima(), modoDistribucion: 'FIFO', referencia: null, observaciones: null });
const recibo = (versionContrato = 2, metodoPago = 'EFECTIVO') => ({ versionContrato, operacionId: 900, cobranzaId: 91, pagoId: 92, codigoPago: 'PAGO-900-1', monto: 80, metodoPago, fechaPago: fechaLima(), fechaAplicacion: fechaLima(),
  aplicaciones: [{ aplicacionId: 93, guiaId: 120, importeAplicado: 80, saldoPendiente: 20 }] });
const reciboCredito = (modoDistribucion = 'FIFO') => ({ ...recibo(4), modoDistribucion, importeTotalAplicado: 50, creditoGenerado: 30, actorId: 1, registradoEn: '2026-11-27T12:00:00Z',
  aplicaciones: [{ aplicacionId: 93, guiaId: 120, importeAplicado: 50, saldoPendiente: 0 }] });
const pagoActual = (estado = 'VIGENTE') => ({ cobranzaId: 91, cliente: { id: 50 }, pago: { pagoId: 92, codigoPago: 'PAGO-900-1', monto: 80, fechaPago: fechaLima(), estado } });
const pagina = <T>(content: T[], page = 0, hasNext = false) => ({ content, page, size: 20, hasNext });

describe('Registro de cobranzas: HTTP, permisos y recuperación', () => {
  let mock: HttpTestingController, cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'fixture', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes),
      provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor, cobranzasCsrfInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()), alCerrar: cierre,
        limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({ 'X-XSRF-TOKEN': 'anterior-fixture' }) } },
    ] }); mock = TestBed.inject(HttpTestingController); vi.spyOn(window, 'confirm').mockReturnValue(true);
  });
  afterEach(() => { try { mock.verify(); } finally { vi.restoreAllMocks(); } });
  const req = (url: string, method = 'GET') => mock.expectOne(r => r.url === url && r.method === method);
  const texto = (r: ReturnType<typeof req>, datos: unknown, status = 200) => r.flush(JSON.stringify(datos), { status, statusText: 'Fixture' });
  const csrf = (token = 'nuevo-fixture') => req('/api/auth/csrf').flush({ token, headerName: 'X-XSRF-TOKEN', parameterName: '_csrf' });
  const abrir = () => RouterTestingHarness.create('/app/cobranzas/nueva');
  const instancia = (h: RouterTestingHarness): RegistroDeCobranza => h.fixture.debugElement.query(By.directive(RegistroDeCobranza)).componentInstance;
  const credito = (total = 40) => texto(req('/api/clientes/50/credito'), { clienteId: 50, creditoDisponibleTotal: total });
  function preparar(f: RegistroDeCobranza, activo = true) {
    f.seleccionar({ ...cliente, activo }); credito(); f.form.patchValue({ monto: '80.00', confirmar: true });
  }
  function dirigir(f: RegistroDeCobranza) {
    f.form.controls.modoDistribucion.setValue('GUIA'); f.cambiarModo(); texto(req('/api/clientes/50/guias'), pagina([guia])); f.elegirGuia(120); f.form.controls.confirmar.setValue(true);
  }
  function enviar(f: RegistroDeCobranza, replay = false) { f.guardar(replay); csrf(); return req('/api/cobranzas', 'POST'); }
  function refrescos(estado = 'VIGENTE', total = 40) {
    texto(req('/api/cobranzas/91'), pagoActual(estado)); credito(total); texto(req('/api/clientes/50/guias'), pagina([guia]));
  }
  function rechazar(r: ReturnType<typeof req>, status = 400) { texto(r, { mensaje: 'privado-no-reproducir' }, status); }

  it.each(['ADMINISTRADOR','VENDEDOR'] as const)('%s ve Nueva cobranza y registra sin actor del cliente HTTP', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const lista = await RouterTestingHarness.create('/app/cobranzas'); lista.detectChanges(); expect(lista.routeNativeElement?.querySelector('a[href="/app/cobranzas/nueva"]')).not.toBeNull();
    await lista.navigateByUrl('/app/cobranzas/nueva'); const f = instancia(lista); preparar(f); const r = enviar(f);
    expect(r.request.withCredentials).toBe(true); expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('nuevo-fixture'); expect(r.request.headers.has('Authorization')).toBe(false);
    expect(r.request.headers.get('Idempotency-Key')).toMatch(/^[a-f0-9-]{36}$/); expect(r.request.body).toBe(jsonCobranza(datos()));
    texto(r, recibo(), 201); refrescos(); lista.detectChanges(); expect(lista.routeNativeElement?.textContent).toContain('Cobranza confirmada');
  });
  it('LECTOR no ve acción, no abre formulario y el servicio no envía POST por ruta directa', async () => {
    usuario.update(u => u ? { ...u, rol: 'LECTOR' } : null); const h = await RouterTestingHarness.create('/app/cobranzas'); h.detectChanges(); expect(h.routeNativeElement?.querySelector('a[href="/app/cobranzas/nueva"]')).toBeNull();
    await h.navigateByUrl('/app/cobranzas/nueva'); h.detectChanges(); expect(h.routeNativeElement?.querySelector('app-registro-cobranza form')).toBeNull();
    TestBed.inject(RegistroCobranzaService).registrar(datos(), 'fixture').subscribe({ error: e => expect(e.status).toBe(403) }); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('busca clientes por nombre y requiere seleccionar ID; texto libre no registra', async () => {
    const h = await abrir(), f = instancia(h); f.busqueda.setValue(' UX052 '); f.buscarClientes(); const r = req('/api/clientes'); expect(r.request.params.get('nombre')).toBe('UX052'); r.flush([cliente]);
    f.form.patchValue({ monto: '80', confirmar: true }); f.guardar(); mock.expectNone('/api/auth/csrf'); expect(f.error()).toContain('Selecciona');
    f.seleccionar(cliente); credito(); expect(f.cliente()?.id).toBe(50); mock.expectNone(r=>r.url.startsWith('/api/admin/'));
  });
  it.each<MetodoPago>(['EFECTIVO','YAPE','PLIN','TRANSFERENCIA_BCP'])('envía el método real %s y FIFO explícito', async metodoPago => {
    const h = await abrir(), f = instancia(h); preparar(f); f.form.controls.metodoPago.setValue(metodoPago); const r = enviar(f);
    expect(JSON.parse(r.request.body)).toMatchObject({ modoDistribucion: 'FIFO', metodoPago }); expect(JSON.parse(r.request.body).guiaId).toBeUndefined(); expect(JSON.parse(r.request.body).aplicaciones).toBeUndefined();
    texto(r, recibo(2, metodoPago), 201); refrescos(); expect(f.recibo()?.metodoPago).toBe(metodoPago);
  });
  it('GUIA envía guiaId y recibo v1 confirma aplicación parcial sin calcularla', async () => {
    const h = await abrir(), f = instancia(h); preparar(f); dirigir(f); const r = enviar(f); expect(JSON.parse(r.request.body)).toMatchObject({ modoDistribucion: 'GUIA', guiaId: 120 });
    const v1 = { ...recibo(1), aplicaciones: undefined, aplicacionId: 93, importeAplicado: 80, saldoPendiente: 20 }; texto(r, v1, 201); refrescos();
    expect(f.recibo()?.aplicaciones).toEqual([{ aplicacionId: 93, guiaId: 120, importeAplicado: '80.00', saldoPendiente: '20.00' }]);
  });
  it('GUIA con excedente acepta v4 y muestra aplicaciones adicionales en el orden recibido', async () => {
    const h = await abrir(), f = instancia(h); preparar(f); dirigir(f); const v4 = reciboCredito('GUIA'); v4.aplicaciones.push({ aplicacionId: 94, guiaId: 121, importeAplicado: 10, saldoPendiente: 20 }); v4.importeTotalAplicado = 60; v4.creditoGenerado = 20;
    texto(enviar(f), v4, 201); refrescos('VIGENTE',60); expect(f.recibo()?.aplicaciones.map(a=>a.guiaId)).toEqual([120,121]); expect(f.recibo()?.creditoGenerado).toBe('20.00');
  });
  it('recibo v4 separa recibido 80, aplicado 50, crédito nuevo 30 y anterior 40 del total GET 70', async () => {
    const h = await abrir(), f = instancia(h); preparar(f); texto(enviar(f), reciboCredito(), 201); refrescos('VIGENTE',70); h.detectChanges();
    expect(f.recibo()?.monto).toBe('80.00'); expect(f.recibo()?.importeTotalAplicado).toBe('50.00'); expect(f.recibo()?.creditoGenerado).toBe('30.00'); expect(f.creditoAnterior()).toBe('40.00'); expect(f.creditoActual()).toBe('70.00');
    expect(h.routeNativeElement?.querySelectorAll('.recibo').length).toBe(1); expect(h.routeNativeElement?.textContent).toContain('no son nuevos ingresos');
  });
  it.each(['ADMINISTRADOR','VENDEDOR'] as const)('cliente inactivo puede pagar deuda con %s sin bloqueo inventado', async rol => {
    usuario.update(u=>u ? {...u,rol}:null); const h=await abrir(), f=instancia(h); preparar(f,false); texto(enviar(f),recibo(),201); refrescos(); expect(f.recibo()).not.toBeNull();
  });
  it('administrador recibe v4 sin aplicaciones para crédito puro de inactivo', async () => {
    const h=await abrir(), f=instancia(h); preparar(f,false); const r={...reciboCredito(), aplicaciones:[], importeTotalAplicado:0, creditoGenerado:80}; texto(enviar(f),r,201); refrescos('VIGENTE',120); expect(f.recibo()?.aplicaciones).toEqual([]);
  });
  it('vendedor conserva 403 del servicio para crédito puro de inactivo sin adoptar éxito', async () => {
    usuario.update(u=>u ? {...u,rol:'VENDEDOR'}:null); const h=await abrir(), f=instancia(h); preparar(f,false); rechazar(enviar(f),403); expect(f.error()).toContain('inactivo'); expect(f.recibo()).toBeNull(); expect(f.reintentable()).toBe(false);
  });
  it.each(['0','-1','1.001','1,50','1e2','100000000000000000.00','NaN',''])('importe inválido %s no provoca escritura ni redondeo', async monto => {
    const h=await abrir(), f=instancia(h); preparar(f); f.form.controls.monto.setValue(monto); f.guardar(); expect(f.error()).not.toBe(''); mock.expectNone('/api/auth/csrf');
  });
  it('precisión decimal completa en JSON enviado y recibo, sin Number', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); f.form.controls.monto.setValue('99999999999999999.99'); const r=enviar(f); expect(r.request.body).toContain('"monto":99999999999999999.99');
    r.flush(JSON.stringify({...reciboCredito(),aplicaciones:[],importeTotalAplicado:0}).replace('"monto":80','"monto":99999999999999999.99').replace('"creditoGenerado":30','"creditoGenerado":99999999999999999.99'),{status:201,statusText:'Created'}); refrescos();
    expect(f.recibo()?.monto).toBe('99999999999999999.99'); expect(f.recibo()?.creditoGenerado).toBe('99999999999999999.99');
  });
  it.each(['2999-01-01','2026-02-30',''])('fecha inválida/futura %s impide enviar', async fechaPago => {
    const h=await abrir(), f=instancia(h); preparar(f); f.form.controls.fechaPago.setValue(fechaPago); f.guardar(); mock.expectNone('/api/auth/csrf');
  });
  it('fecha anterior de pago conserva fecha de aplicación distinta en Lima', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); f.form.controls.fechaPago.setValue('2026-01-01'); texto(enviar(f),{...recibo(),fechaPago:'2026-01-01'},201); refrescos(); expect(f.recibo()?.fechaAplicacion).toBe(fechaLima());
  });
  it('confirmación obligatoria, referencia y observaciones tienen límites reales', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); f.form.controls.confirmar.setValue(false); f.guardar(); mock.expectNone('/api/auth/csrf');
    f.form.patchValue({confirmar:true,referencia:'x'.repeat(101),observaciones:'x'.repeat(1001)}); f.guardar(); mock.expectNone('/api/auth/csrf');
    f.form.patchValue({referencia:' Referencia "Ñ" ',observaciones:' Ensayo\nseguro '}); const r=enviar(f); expect(JSON.parse(r.request.body)).toMatchObject({referencia:'Referencia "Ñ"',observaciones:'Ensayo\nseguro'}); rechazar(r);
  });
  it('no selecciona guía de otro cliente, anulada o futura; consulta paginada sin N+1', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); f.form.controls.modoDistribucion.setValue('GUIA'); f.cambiarModo(); const r=req('/api/clientes/50/guias'); texto(r,pagina([{...guia,clienteId:51}])); expect(f.errorGuias()).not.toBe('');
    f.cargarGuias(); texto(req('/api/clientes/50/guias'),pagina([{...guia,estado:'ANULADA'},{...guia,id:121,fechaEntrega:'2999-01-01'}, {...guia,id:122}],0,true));
    f.elegirGuia(120); expect(f.guia()).toBeNull(); f.elegirGuia(121); expect(f.guia()).toBeNull(); f.elegirGuia(122); expect(f.guia()?.id).toBe(122);
    f.paginarGuias(1); const p=req('/api/clientes/50/guias'); expect(p.request.params.get('page')).toBe('1'); texto(p,pagina([],1)); expect(f.guia()).toBeNull(); mock.expectNone(r=>r.url.startsWith('/api/guias/'));
  });
  it('cancela lecturas del cliente anterior y no conserva su guía', async () => {
    const h=await abrir(), f=instancia(h); f.form.controls.modoDistribucion.setValue('GUIA'); f.seleccionar(cliente); const c=req('/api/clientes/50/credito'),g=req('/api/clientes/50/guias'); f.seleccionar({...cliente,id:51});
    expect(c.cancelled && g.cancelled).toBe(true); texto(req('/api/clientes/51/credito'),{clienteId:51,creditoDisponibleTotal:0}); texto(req('/api/clientes/51/guias'),pagina([])); expect(f.guia()).toBeNull();
  });
  it('token CSRF inválido impide POST y un reintento explícito renueva token', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); f.guardar(); req('/api/auth/csrf').flush({token:'incompatible',headerName:'Otro',parameterName:'_csrf'}); mock.expectNone('/api/cobranzas'); expect(f.recibo()).toBeNull();
    f.guardar(true); csrf('token-renovado'); const r=req('/api/cobranzas','POST'); expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('token-renovado'); rechazar(r);
  });
  it('403 CSRF conserva cuerpo/clave y permite replay explícito con nuevo token', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); const r=enviar(f),body=r.request.body,key=r.request.headers.get('Idempotency-Key'); texto(r,{codigo:'CSRF_INVALIDO'},403);
    const replay=enviar(f,true); expect(replay.request.body).toBe(body); expect(replay.request.headers.get('Idempotency-Key')).toBe(key); texto(replay,recibo(),201); refrescos();
  });
  it('doble clic bloquea CSRF duplicado y POST simultáneo; guard de salida espera envío', async () => {
    const h=await abrir(), f=instancia(h); preparar(f); f.guardar(); f.guardar(); f.guardar(true); const token=req('/api/auth/csrf'); mock.expectNone('/api/auth/csrf'); token.flush({token:'n',headerName:'X-XSRF-TOKEN',parameterName:'_csrf'});
    const r=req('/api/cobranzas','POST'); f.guardar(); f.cancelar(); expect(f.puedeSalir()).toBe(false); expect(TestBed.inject(Router).url).toBe('/app/cobranzas/nueva'); rechazar(r);
  });
  it.each([0,500,503])('HTTP %s puede persistir sin respuesta: conserva intento, GET no confirma, replay exacto', async status => {
    const h=await abrir(), f=instancia(h); preparar(f); const r=enviar(f), body=r.request.body,key=r.request.headers.get('Idempotency-Key');
    if(status===0) r.error(new ProgressEvent('error')); else rechazar(r,status);
    expect(f.bloqueado()).toBe(true); expect(f.recibo()).toBeNull(); mock.expectNone('/api/cobranzas');
    f.consultar(); texto(req('/api/clientes/50/cobranzas'),pagina([pagoActual()])); credito(); expect(f.recibo()).toBeNull();
    // Incluso un cambio programático no reemplaza el cuerpo inmovilizado.
    f.form.controls.monto.setValue('90'); const replay=enviar(f,true); expect(replay.request.body).toBe(body); expect(replay.request.headers.get('Idempotency-Key')).toBe(key);
    texto(replay,recibo(),201); refrescos('REVERTIDO'); expect(f.estadoActual()).toBe('REVERTIDO'); expect(f.recibo()?.monto).toBe('80.00');
  });
  it('409 no se asume duplicado: conserva borrador y edición explícita produce clave nueva', async () => {
    const h=await abrir(),f=instancia(h); preparar(f); const r=enviar(f),key=r.request.headers.get('Idempotency-Key'); rechazar(r,409); expect(f.error()).toContain('otra regla'); expect(f.form.controls.monto.value).toBe('80.00');
    f.consultar(); texto(req('/api/clientes/50/cobranzas'),pagina([])); credito(); h.detectChanges(); expect(h.routeNativeElement?.textContent).toContain('Esto no descarta un registro'); expect(f.recibo()).toBeNull(); f.editarRechazado(); f.form.patchValue({monto:'90',confirmar:true}); const nuevo=enviar(f); expect(nuevo.request.headers.get('Idempotency-Key')).not.toBe(key); expect(nuevo.request.body).toContain('"monto":90.00'); rechazar(nuevo);
  });
  it.each([400,404])('HTTP %s conserva valores pero exige corregir/confirmar otro intento', async status => {
    const h=await abrir(),f=instancia(h); preparar(f); rechazar(enviar(f),status); expect(f.bloqueado()).toBe(false); expect(f.form.controls.confirmar.value).toBe(false); expect(f.form.controls.monto.value).toBe('80.00');
  });
  it.each([200,201])('HTTP %s sin recibo compatible nunca anuncia éxito', async status => {
    const h=await abrir(),f=instancia(h); preparar(f); texto(enviar(f),status===200?recibo():{...recibo(),monto:81},status); expect(f.recibo()).toBeNull(); expect(f.reintentable()).toBe(true); expect(f.bloqueado()).toBe(true);
  });
  it('401 de POST limpia datos y redirige a login', async () => {
    const h=await abrir(),f=instancia(h); preparar(f); rechazar(enviar(f),401); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe('/login'); expect(f.cliente()).toBeNull(); expect(f.creditoAnterior()).toBeNull(); expect(f.recibo()).toBeNull();
  });
  it('401 al obtener CSRF también limpia sesión y no envía POST', async () => {
    const h=await abrir(),f=instancia(h); preparar(f); f.guardar(); req('/api/auth/csrf').flush({}, {status:401,statusText:'Unauthorized'}); await h.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe('/login'); expect(f.cliente()).toBeNull(); expect(f.creditoAnterior()).toBeNull(); mock.expectNone('/api/cobranzas');
  });
  it('logout cancela POST en curso, descarta clave y datos sin persistirlos', async () => {
    const h=await abrir(),f=instancia(h); preparar(f); const r=enviar(f); usuario.set(null); cierre.next(); expect(r.cancelled).toBe(true); expect(f.cliente()).toBeNull(); expect(f.form.controls.monto.value).toBe(''); expect(f.guia()).toBeNull(); expect(f.reintentable()).toBe(false); expect(localStorage.length+sessionStorage.length).toBe(0);
  });
  it('Cancelar no escribe y requiere confirmar el descarte del borrador', async () => {
    const h=await abrir(),f=instancia(h); preparar(f); vi.mocked(window.confirm).mockReturnValue(false); f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe('/app/cobranzas/nueva'); mock.expectNone('/api/auth/csrf');
    vi.mocked(window.confirm).mockReturnValue(true); f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe('/app/cobranzas');
  });
  it('recibo confirmado conserva éxito si falla GET posterior, permite reconsulta sin POST', async () => {
    const h=await abrir(),f=instancia(h); preparar(f); texto(enviar(f),recibo(),201); rechazar(req('/api/cobranzas/91'),500); credito(); texto(req('/api/clientes/50/guias'),pagina([])); expect(f.recibo()).not.toBeNull(); expect(f.errorConsulta()).toContain('recibo confirmado'); f.consultar(); refrescos(); mock.expectNone('/api/cobranzas');
  });
});

describe('Recibos de cobranza exactos y compatibles con el contrato', () => {
  it.each([0,3,5])('rechaza versión %s no soportada por estas modalidades', version => expect(()=>leerReciboCobranza(JSON.stringify(recibo(version)),datos(),1)).toThrow());
  it.each(['monto','metodoPago','fechaPago','codigoPago','operacionId','cobranzaId','pagoId','fechaAplicacion'])('rechaza identidad/campo incompatible %s', campo => {
    const r:Record<string,unknown>={...recibo()}; r[campo]=null; expect(()=>leerReciboCobranza(JSON.stringify(r),datos(),1)).toThrow();
  });
  it('rechaza v4 de otro actor o modalidad y aplicaciones repetidas', () => {
    for(const r of [{...reciboCredito(),actorId:2},{...reciboCredito(),modoDistribucion:'GUIA'},{...recibo(),aplicaciones:[recibo().aplicaciones[0],recibo().aplicaciones[0]]}]) expect(()=>leerReciboCobranza(JSON.stringify(r),datos(),1)).toThrow();
  });
  it('no acepta un objeto o string como literal monetario ni una inyección de marcador', () => {
    for(const monto of ['80.00',{numeroJson:'80.00'},null]) expect(()=>leerReciboCobranza(JSON.stringify({...recibo(),monto}),datos(),1)).toThrow();
  });
  it.each([{...reciboCredito(),importeTotalAplicado:51},{...reciboCredito(),creditoGenerado:31},{...recibo(),aplicaciones:[]}])('rechaza totales incompatibles del recibo sin mostrar éxito', r => {
    expect(()=>leerReciboCobranza(JSON.stringify(r),datos(),1)).toThrow();
  });
});
