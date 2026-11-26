import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject, of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AutenticacionService, Rol, Usuario } from '../auth/autenticacion.service';
import { autenticacionInterceptor } from '../auth/autenticacion.interceptor';
import { clientesCsrfInterceptor } from './clientes-csrf.interceptor';
import { ClienteFormulario } from './cliente-formulario';
import { ClientesService } from './clientes.service';
import { routes } from '../app.routes';

const cliente = (id = 1, activo = true, version = 2) => ({ id, nombre: 'Cliente administrativo de prueba', documento: '00123456', telefono: '999000111', direccion: 'Dirección existente', activo, version, creadoEn: '2026-11-25T18:00:00Z', actualizadoEn: null });
const datos = { nombre: 'Cliente administrativo de prueba', documento: '00123456', telefono: '999000111', direccion: 'Dirección existente' };
describe('Gestión administrativa de clientes con sesión e idempotencia', () => {
  let mock: HttpTestingController;
  let cierre: Subject<void>;
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set({ id: 1, nombre: 'Prueba', username: 'prueba', rol: 'ADMINISTRADOR', activo: true }); cierre = new Subject<void>();
    TestBed.configureTestingModule({ providers: [provideRouter(routes),
      provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor, clientesCsrfInterceptor])), provideHttpClientTesting(),
      { provide: AutenticacionService, useValue: { usuario, estaAutenticado: () => !!usuario(), restaurar: () => of(!!usuario()),
        alCerrar: cierre, limpiar: () => { usuario.set(null); cierre.next(); }, cabecerasCsrf: () => ({ 'X-XSRF-TOKEN': 'token-anterior-fixture' }) } },
    ] }); mock = TestBed.inject(HttpTestingController);
  });
  afterEach(() => { try { mock.verify(); } finally { vi.restoreAllMocks(); } });
  const req = (url: string, method = 'GET') => mock.expectOne(r => r.url === url && r.method === method);
  const abrir = (ruta = '/app/clientes/nuevo') => RouterTestingHarness.create(ruta);
  const form = (h: RouterTestingHarness): ClienteFormulario => h.fixture.debugElement.query(By.directive(ClienteFormulario)).componentInstance;
  const csrf = (token = 'token-nuevo-fixture') => req('/api/auth/csrf').flush({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token });
  const rechazado = (r: ReturnType<typeof req>, status = 400) => r.flush({ detalle: 'contenido-privado' }, { status, statusText: 'Error' });
  async function verificarFicha(h: RouterTestingHarness, valor = cliente()) {
    await h.fixture.whenStable(); req(`/api/clientes/${valor.id}`).flush(valor);
    req(`/api/clientes/${valor.id}/estado-cuenta`).flush({ cliente: { id: valor.id, nombre: valor.nombre }, deudaPendienteTotal: 0, creditoDisponible: 0, cantidadGuiasPendientes: 0, importeVigenteTotal: 0, totalAplicado: 0, ultimoPago: null });
    req(`/api/clientes/${valor.id}/guias`).flush({ content: [], page: 0, size: 20, hasNext: false }); h.detectChanges();
  }
  async function editar(activo = true, estado = false) {
    const h = await abrir(`/app/clientes/1/${estado ? 'estado' : 'editar'}`); req('/api/clientes/1').flush(cliente(1, activo)); h.detectChanges(); return h;
  }
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR'])('%s crea con par CSRF nuevo, recibe ID y consulta la ficha real', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar();
    mock.expectNone(r => r.method === 'POST'); csrf(); const r = req('/api/clientes', 'POST');
    expect(r.request.withCredentials).toBe(true); expect(r.request.headers.has('Authorization')).toBe(false);
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('token-nuevo-fixture'); expect(r.request.body).toEqual(datos);
    expect(r.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/);
    r.flush({ contrato: 1, operacionId: 99, cliente: cliente(101) }, { status: 201, statusText: 'Created' });
    await verificarFicha(h, cliente(101)); expect(TestBed.inject(Router).url).toBe('/app/clientes/101');
    expect(h.routeNativeElement?.textContent).toContain('Cliente creado correctamente');
  });
  it.each(['', '   '])('rechaza nombre obligatorio vacío %j sin solicitar CSRF ni POST', async nombre => {
    const h = await abrir(); const f = form(h); f.form.controls.nombre.setValue(nombre); f.guardar();
    expect(f.form.controls.nombre.invalid).toBe(true); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it.each([['nombre', 100], ['documento', 20], ['telefono', 20], ['direccion', 150]] as const)('valida el máximo real de %s', async (campo, maximo) => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.form.controls[campo].setValue('a'.repeat(maximo + 1)); f.guardar();
    expect(f.form.controls[campo].invalid).toBe(true); mock.expectNone('/api/auth/csrf');
  });
  it('admite documento alfanumérico sin imponer DNI/RUC y normaliza opcionales a null', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue({ nombre: ' Nombre ', documento: ' 00DOC-A ', telefono: '   ', direccion: '' }); f.guardar(); csrf();
    const r = req('/api/clientes', 'POST'); expect(r.request.body).toEqual({ nombre: 'Nombre', documento: '00DOC-A', telefono: null, direccion: null }); rechazado(r);
  });
  it('no inventa una regla de duplicados por nombre/documento y distingue dos altas intencionales', async () => {
    const h = await abrir(); form(h).form.patchValue(datos); form(h).guardar(); csrf(); const primera = req('/api/clientes', 'POST'); const clave = primera.request.headers.get('Idempotency-Key');
    primera.flush({ contrato: 1, operacionId: 100, cliente: cliente(101) }, { status: 201, statusText: 'Created' }); await verificarFicha(h, cliente(101));
    await h.navigateByUrl('/app/clientes/nuevo'); form(h).form.patchValue(datos); form(h).guardar(); csrf(); const segunda = req('/api/clientes', 'POST');
    expect(segunda.request.body).toEqual(primera.request.body); expect(segunda.request.headers.get('Idempotency-Key')).not.toBe(clave);
    segunda.flush({ contrato: 1, operacionId: 101, cliente: cliente(102) }, { status: 201, statusText: 'Created' }); await verificarFicha(h, cliente(102));
  });
  it('precarga campos y evita PUT sin cambios, incluso si solo se modifica el motivo', async () => {
    const h = await editar(); const f = form(h); expect(f.form.controls.telefono.value).toBe(datos.telefono);
    f.form.controls.motivo.setValue('Motivo sin cambios'); f.form.controls.nombre.setValue(' '+datos.nombre+' '); f.guardar();
    expect(f.aviso()).toContain('No hay cambios'); mock.expectNone('/api/auth/csrf');
  });
  it('editar exige motivo y no permite exceder 1000 caracteres', async () => {
    const h = await editar(); const f = form(h); f.form.controls.nombre.setValue('Nombre corregido'); f.guardar();
    expect(f.form.controls.motivo.invalid).toBe(true); f.form.controls.motivo.setValue('x'.repeat(1001)); f.guardar(); mock.expectNone('/api/auth/csrf');
  });
  it('edita todos los campos administrativos con versión y motivo sin perder los opcionales existentes', async () => {
    const h = await editar(); const f = form(h); f.form.patchValue({ nombre: 'Nombre corregido', motivo: 'Corrección autorizada' }); f.guardar(); csrf();
    const r = req('/api/clientes/1', 'PUT'); expect(r.request.body).toEqual({ ...datos, nombre: 'Nombre corregido', version: 2, motivo: 'Corrección autorizada' });
    expect(r.request.body.activo).toBeUndefined(); expect(r.request.body.deuda).toBeUndefined();
    const nuevo = { ...cliente(1, true, 3), nombre: 'Nombre corregido' }; r.flush({ contrato: 1, operacionId: 99, cliente: nuevo }); await verificarFicha(h, nuevo);
    expect(h.routeNativeElement?.textContent).toContain('Nombre corregido'); expect(h.routeNativeElement?.textContent).toContain('Datos del cliente actualizados');
  });
  it.each([true, false])('ADMINISTRADOR cambia estado desde activo=%s solo tras confirmar', async activo => {
    const h = await editar(activo, true); const f = form(h); f.form.controls.motivo.setValue('Cambio autorizado'); f.guardar();
    mock.expectNone('/api/auth/csrf'); expect(f.form.controls.confirmar.invalid).toBe(true);
    f.form.controls.confirmar.setValue(true); f.guardar(); csrf(); const r = req('/api/clientes/1/estado', 'PATCH');
    expect(r.request.body).toEqual({ activo: !activo, version: 2, motivo: 'Cambio autorizado' });
    const nuevo = cliente(1, !activo, 3); r.flush({ contrato: 1, operacionId: 100, cliente: nuevo }); await verificarFicha(h, nuevo);
    expect(h.routeNativeElement?.textContent).toContain(activo ? 'Su historial se conserva' : 'Cliente reactivado');
  });
  it.each<Rol>(['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'])('muestra únicamente las acciones autorizadas para %s', async rol => {
    usuario.update(u => u ? { ...u, rol } : null); const h = await RouterTestingHarness.create('/app/clientes'); req('/api/clientes').flush([cliente()]); h.detectChanges();
    expect(!!h.routeNativeElement?.querySelector('a[href="/app/clientes/nuevo"]')).toBe(rol !== 'LECTOR');
    await h.navigateByUrl('/app/clientes/1'); req('/api/clientes/1').flush(cliente()); req('/api/clientes/1/estado-cuenta').flush({ cliente: { id: 1 }, deudaPendienteTotal: 0, creditoDisponible: 0, cantidadGuiasPendientes: 0, importeVigenteTotal: 0, totalAplicado: 0, ultimoPago: null }); req('/api/clientes/1/guias').flush({ content: [], page: 0, size: 20, hasNext: false }); h.detectChanges();
    expect(!!h.routeNativeElement?.querySelector('a[href="/app/clientes/1/editar"]')).toBe(rol !== 'LECTOR');
    expect(!!h.routeNativeElement?.querySelector('a[href="/app/clientes/1/estado"]')).toBe(rol === 'ADMINISTRADOR');
  });
  it('LECTOR no puede abrir formularios ni escribir invocando directamente el servicio', async () => {
    usuario.update(u => u ? { ...u, rol: 'LECTOR' } : null); const h = await abrir(); expect(h.routeNativeElement?.textContent).toContain('modo consulta');
    let status = 0; TestBed.inject(ClientesService).crear(datos, 'clave-prueba').subscribe({ error: e => status = e.status }); expect(status).toBe(403); mock.expectNone(r => r.url.startsWith('/api/'));
  });
  it('VENDEDOR edita pero no puede cambiar estado por ruta ni por servicio', async () => {
    usuario.update(u => u ? { ...u, rol: 'VENDEDOR' } : null); const h = await abrir('/app/clientes/1/estado'); expect(h.routeNativeElement?.textContent).toContain('modo consulta');
    let status = 0; TestBed.inject(ClientesService).cambiarEstado(1, { activo: false, version: 2, motivo: 'Prueba' }, 'clave-prueba').subscribe({ error: e => status = e.status }); expect(status).toBe(403); mock.expectNone('/api/auth/csrf');
  });
  it.each([400, 403, 409, 500, 0])('maneja HTTP %s sin exponer cuerpos ni reintentar automáticamente', async status => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar(); csrf(); const r = req('/api/clientes', 'POST');
    if (status === 0) r.error(new ProgressEvent('error')); else rechazado(r, status);
    h.detectChanges(); expect(f.error()).not.toBe(''); expect(h.routeNativeElement?.textContent).not.toContain('contenido-privado'); mock.expectNone('/api/auth/csrf');
    expect(f.bloqueado()).toBe(status !== 400);
  });
  it('403 CSRF_INVALIDO permite solo reintento explícito con token fresco, misma clave y cuerpo', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar(); csrf('token-1'); const r = req('/api/clientes', 'POST');
    r.flush({ codigo: 'CSRF_INVALIDO' }, { status: 403, statusText: 'Forbidden' }); mock.expectNone('/api/auth/csrf');
    f.guardar(); mock.expectNone('/api/auth/csrf'); f.guardar(true); csrf('token-2'); const segunda = req('/api/clientes', 'POST');
    expect(segunda.request.headers.get('X-XSRF-TOKEN')).toBe('token-2'); expect(segunda.request.headers.get('Idempotency-Key')).toBe(r.request.headers.get('Idempotency-Key')); expect(segunda.request.body).toEqual(r.request.body); rechazado(segunda);
  });
  it('una respuesta CSRF fuera de contrato o su error impide enviar el POST', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar(); req('/api/auth/csrf').flush({ headerName: 'Otro', parameterName: '_csrf', token: 'fixture' });
    mock.expectNone(r => r.method === 'POST'); expect(f.error()).not.toBe('');
  });
  it('pérdida de respuesta conserva el cuerpo original aunque cambien controles programáticamente', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar(); csrf(); const r = req('/api/clientes', 'POST'); r.error(new ProgressEvent('error'));
    f.form.controls.nombre.setValue('No debe reenviarse'); f.guardar(true); csrf('nuevo-token'); const segunda = req('/api/clientes', 'POST');
    expect(segunda.request.body).toEqual(datos); expect(segunda.request.headers.get('Idempotency-Key')).toBe(r.request.headers.get('Idempotency-Key')); rechazado(segunda);
  });
  it('409 conserva borrador y versión; recargar exige confirmar y obtiene una clave nueva', async () => {
    const h = await editar(); const f = form(h); f.form.patchValue({ nombre: 'Borrador propio', motivo: 'Corrección' }); f.guardar(); csrf(); const r = req('/api/clientes/1', 'PUT'); rechazado(r, 409);
    f.cargar(true); req('/api/clientes/1').flush({ ...cliente(1, true, 5), nombre: 'Cambio de otra persona' }); expect(f.form.controls.nombre.value).toBe('Borrador propio');
    const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false); f.usarActuales(); expect(f.base()?.version).toBe(2);
    confirmar.mockReturnValue(true); f.usarActuales(); expect(f.base()?.version).toBe(5); expect(f.form.controls.nombre.value).toBe('Cambio de otra persona');
    f.form.patchValue({ nombre: 'Corrección revisada', motivo: 'Revisado' }); f.guardar(); csrf(); const nuevo = req('/api/clientes/1', 'PUT'); expect(nuevo.request.body.version).toBe(5); expect(nuevo.request.headers.get('Idempotency-Key')).not.toBe(r.request.headers.get('Idempotency-Key')); rechazado(nuevo);
  });
  it('bloquea doble envío y navegación mientras se espera confirmación', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar(); f.guardar(); csrf(); const r = req('/api/clientes', 'POST'); f.guardar();
    expect(f.puedeSalir()).toBe(false); f.cancelar(); expect(TestBed.inject(Router).url).toBe('/app/clientes/nuevo'); mock.expectNone('/api/auth/csrf'); rechazado(r);
  });
  it('cancelar no escribe y respeta la decisión de conservar un borrador', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false);
    f.cancelar(); await h.fixture.whenStable(); expect(TestBed.inject(Router).url).toBe('/app/clientes/nuevo');
    confirmar.mockReturnValue(true); f.cancelar(); await h.fixture.whenStable(); req('/api/clientes').flush([]); mock.expectNone(r => r.method !== 'GET');
  });
  it('401 limpia campos e intento y permite llegar a Login', async () => {
    const h = await editar(); const f = form(h); f.form.patchValue({ nombre: 'Dato privado', motivo: 'Corrección' }); f.guardar(); csrf(); rechazado(req('/api/clientes/1', 'PUT'), 401);
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login')); expect(f.form.controls.nombre.value).toBe(''); expect(f.base()).toBeNull();
  });
  it('logout cancela también el preflight CSRF, borra datos y no permite respuestas tardías', async () => {
    const h = await editar(); const f = form(h); f.form.patchValue({ nombre: 'Dato privado', motivo: 'Corrección' }); f.guardar(); const token = req('/api/auth/csrf');
    usuario.set(null); cierre.next(); expect(token.cancelled).toBe(true); expect(f.base()).toBeNull(); expect(f.form.controls.nombre.value).toBe(''); mock.expectNone(r => r.method === 'PUT'); expect(() => token.flush({ token: 'tardío' })).toThrow();
  });
  it('cambio de ID cancela la lectura anterior y un 404 no permite editar el cliente previo', async () => {
    const h = await abrir('/app/clientes/1/editar'); const anterior = req('/api/clientes/1'); await h.navigateByUrl('/app/clientes/2/editar'); expect(anterior.cancelled).toBe(true);
    rechazado(req('/api/clientes/2'), 404); const f = form(h); expect(f.base()).toBeNull(); f.guardar(); mock.expectNone('/api/auth/csrf');
  });
  it('un recibo inesperado se trata como resultado incierto y conserva la misma clave', async () => {
    const h = await abrir(); const f = form(h); f.form.patchValue(datos); f.guardar(); csrf(); const r = req('/api/clientes', 'POST'); r.flush({ contrato: 9 });
    expect(f.reintentable()).toBe(true); f.guardar(true); csrf(); const segundo = req('/api/clientes', 'POST'); expect(segundo.request.headers.get('Idempotency-Key')).toBe(r.request.headers.get('Idempotency-Key')); rechazado(segundo);
  });
});
