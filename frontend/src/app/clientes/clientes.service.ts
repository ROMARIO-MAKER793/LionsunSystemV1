import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import type { ClienteDetalle, EstadoCuenta, GuiaCliente, Pagina, CobranzaCliente, CreditoCliente, MovimientosCredito } from './ficha-cliente.model';
import type { DatosCliente, EdicionCliente, EstadoCliente, ReciboCliente } from './cliente-escritura.model';

export interface Cliente { id: number; nombre: string; documento: string | null; activo: boolean }
export interface ConsultaClientes { page: number; size: number; nombre: string; dni: string }

function esCliente(valor: unknown): valor is Cliente {
  if (valor === null || typeof valor !== 'object') return false;
  const cliente = valor as Record<string, unknown>;
  return typeof cliente['id'] === 'number' && Number.isInteger(cliente['id']) && cliente['id'] > 0 &&
    typeof cliente['nombre'] === 'string' && typeof cliente['activo'] === 'boolean' &&
    (cliente['documento'] === null || typeof cliente['documento'] === 'string');
}

@Injectable({ providedIn: 'root' })
export class ClientesService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  private consultaListado: ConsultaClientes = { page: 0, size: 20, nombre: '', dni: '' };
  private confirmacion: { id: number; mensaje: string } | null = null;
  constructor() {
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.consultaListado = { page: 0, size: 20, nombre: '', dni: '' };
      this.confirmacion = null;
    });
  }
  recordarConsulta(consulta: ConsultaClientes): void { this.consultaListado = { ...consulta }; }
  recuperarConsulta(): ConsultaClientes { return { ...this.consultaListado }; }
  puedeEditar(): boolean { return ['ADMINISTRADOR', 'VENDEDOR'].includes(this.auth.usuario()?.rol ?? ''); }
  puedeCambiarEstado(): boolean { return this.auth.usuario()?.rol === 'ADMINISTRADOR'; }
  confirmar(id: number, mensaje: string): void { this.confirmacion = { id, mensaje }; }
  tomarConfirmacion(id: number): string {
    const mensaje = this.confirmacion?.id === id ? this.confirmacion.mensaje : '';
    this.confirmacion = null; return mensaje;
  }
  crear(datos: DatosCliente, clave: string) { return this.escribir('POST', '/api/clientes', datos, clave); }
  editar(id: number, datos: EdicionCliente, clave: string) { return this.escribir('PUT', `/api/clientes/${id}`, datos, clave, id); }
  cambiarEstado(id: number, datos: EstadoCliente, clave: string) { return this.escribir('PATCH', `/api/clientes/${id}/estado`, datos, clave, id); }
  private escribir(metodo: 'POST' | 'PUT' | 'PATCH', ruta: string, cuerpo: DatosCliente | EstadoCliente, clave: string, id?: number) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!(metodo === 'PATCH' ? this.puedeCambiarEstado() : this.puedeEditar())) return throwError(() => new HttpErrorResponse({ status: 403 }));
      return this.http.request<ReciboCliente>(metodo, ruta, { body: cuerpo, headers: { 'Idempotency-Key': clave } }).pipe(map(recibo => {
        if (recibo?.contrato !== 1 || !Number.isInteger(recibo.operacionId) || recibo.operacionId <= 0 ||
            !Number.isInteger(recibo.cliente?.id) || recibo.cliente.id <= 0 || (id !== undefined && recibo.cliente.id !== id) ||
            !Number.isSafeInteger(recibo.cliente.version) || recibo.cliente.version < 0 ||
            typeof recibo.cliente.activo !== 'boolean' || typeof recibo.cliente.nombre !== 'string') throw new Error('No se pudo interpretar el recibo');
        return recibo;
      }));
    });
  }
  private consultar<T>(ruta: string, params = new HttpParams()) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? '')) {
        return throwError(() => new HttpErrorResponse({ status: 403 }));
      }
      return this.http.get<T>(ruta, { params });
    });
  }
  obtener(id: number) { return this.consultar<ClienteDetalle>(`/api/clientes/${id}`); }
  estadoCuenta(id: number) { return this.consultar<EstadoCuenta>(`/api/clientes/${id}/estado-cuenta`); }
  guias(id: number, page: number) { return this.consultar<Pagina<GuiaCliente>>(`/api/clientes/${id}/guias`, this.pagina(page)); }
  cobranzas(id: number, page: number) { return this.consultar<Pagina<CobranzaCliente>>(`/api/clientes/${id}/cobranzas`, this.pagina(page)); }
  credito(id: number, page: number) { return this.consultar<CreditoCliente>(`/api/clientes/${id}/credito`, this.pagina(page)); }
  movimientosCredito(id: number, page: number) { return this.consultar<MovimientosCredito>(`/api/clientes/${id}/credito/movimientos`, this.pagina(page)); }
  private pagina(page: number): HttpParams { return new HttpParams().set('page', page).set('size', 20); }
  listar(consulta: ConsultaClientes) {
      let params = new HttpParams().set('page', consulta.page).set('size', consulta.size);
      if (consulta.nombre) params = params.set('nombre', consulta.nombre);
      if (consulta.dni) params = params.set('dni', consulta.dni);
      return this.consultar<unknown>('/api/clientes', params).pipe(map(datos => {
        if (!Array.isArray(datos) || datos.length > consulta.size || !datos.every(esCliente)) {
          throw new Error('Respuesta de clientes inesperada');
        }
        return datos.map(({ id, nombre, documento, activo }) => ({ id, nombre, documento, activo }));
      }));
  }
}
