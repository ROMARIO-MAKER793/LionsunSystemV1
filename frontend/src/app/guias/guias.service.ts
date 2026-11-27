import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ClientesService } from '../clientes/clientes.service';
import type { GuiaCliente } from '../clientes/ficha-cliente.model';
import type { GuiaDetalle, HistorialGuia } from './guia-detalle.model';
import { RegistroGuia, ReciboRegistroGuia, jsonRegistroGuia } from './registro-guia.model';
import type { CorreccionGuia, ReciboCorreccionGuia } from './correccion-guia.model';

export interface ConsultaGuias { modo: 'numero' | 'cliente'; numero: string; clienteId: number | null; page: number }
export const consultaInicial = (): ConsultaGuias => ({ modo: 'numero', numero: '', clienteId: null, page: 0 });
function esGuia(valor: unknown): valor is GuiaCliente {
  if (!valor || typeof valor !== 'object') return false;
  const g = valor as Record<string, unknown>;
  return typeof g['id'] === 'number' && Number.isInteger(g['id']) && g['id'] > 0 &&
    typeof g['clienteId'] === 'number' && Number.isInteger(g['clienteId']) && g['clienteId'] > 0 &&
    typeof g['numeroGuia'] === 'string' && /^[0-9]{6}$/.test(g['numeroGuia']) &&
    typeof g['fechaEntrega'] === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(g['fechaEntrega']) &&
    typeof g['importeVigente'] === 'number' && Number.isFinite(g['importeVigente']) && g['importeVigente'] >= 0 &&
    typeof g['saldoPendiente'] === 'number' && Number.isFinite(g['saldoPendiente']) && g['saldoPendiente'] >= 0 &&
    ['VIGENTE', 'ANULADA'].includes(String(g['estado']));
}
@Injectable({ providedIn: 'root' })
export class GuiasService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  private readonly clientes = inject(ClientesService);
  private consulta = consultaInicial();
  private confirmacion: { id: number; mensaje: string } | null = null;
  constructor() { this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => { this.consulta = consultaInicial(); this.confirmacion = null; }); }
  puedeCrear(): boolean { return ['ADMINISTRADOR', 'VENDEDOR'].includes(this.auth.usuario()?.rol ?? ''); }
  puedeCorregir(guia: GuiaDetalle): boolean {
    const usuario = this.auth.usuario();
    // Los antecedentes completos no están en el DTO. Su comprobación corresponde al servidor.
    return this.auth.estaAutenticado() && guia.estado === 'VIGENTE' && guia.operacionAnulacionId === null &&
      (usuario?.rol === 'ADMINISTRADOR' || (usuario?.rol === 'VENDEDOR' && usuario.id === guia.vendedorId));
  }
  corregir(base: GuiaDetalle, datos: Readonly<CorreccionGuia>, clave: string) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!this.puedeCorregir(base)) return throwError(() => new HttpErrorResponse({ status: 403 }));
      // Proyección explícita: nunca enviar cliente, número, importe, actor o estado.
      const cuerpo: CorreccionGuia = { version: datos.version, motivo: datos.motivo };
      if (datos.cantidadDocenas !== undefined) cuerpo.cantidadDocenas = datos.cantidadDocenas;
      if (datos.fechaEntrega !== undefined) cuerpo.fechaEntrega = datos.fechaEntrega;
      if (datos.observaciones !== undefined) cuerpo.observaciones = datos.observaciones;
      return this.http.patch<ReciboCorreccionGuia>(`/api/guias/${base.id}`, cuerpo, {
        observe: 'response', headers: { 'Idempotency-Key': clave },
      }).pipe(map(respuesta => {
        const r = respuesta.body, g = r?.guia;
        if (respuesta.status !== 200 || r?.version !== 1 || !Number.isInteger(r.operacionId) || r.operacionId <= 0 ||
            !g || !esGuia(g) || g.id !== base.id || g.clienteId !== base.clienteId || g.numeroGuia !== base.numeroGuia ||
            g.vendedorId !== base.vendedorId || !Number.isSafeInteger(g.version) || g.version <= datos.version ||
            g.cantidadDocenas !== (cuerpo.cantidadDocenas ?? base.cantidadDocenas) ||
            g.fechaEntrega !== (cuerpo.fechaEntrega ?? base.fechaEntrega) ||
            g.observaciones !== (cuerpo.observaciones === undefined ? base.observaciones : cuerpo.observaciones) || g.estado !== 'VIGENTE') {
          throw new Error('No se pudo confirmar la corrección');
        }
        this.confirmacion = { id: base.id, mensaje: 'Datos de la guía corregidos. El detalle consulta su estado actual.' };
        return r;
      }));
    });
  }
  tomarConfirmacion(id: number): string {
    const mensaje = this.confirmacion?.id === id ? this.confirmacion.mensaje : '';
    this.confirmacion = null; return mensaje;
  }
  registrar(datos: RegistroGuia, clave: string) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!this.puedeCrear()) return throwError(() => new HttpErrorResponse({ status: 403 }));
      return this.http.post<ReciboRegistroGuia>('/api/guias', jsonRegistroGuia(datos), {
        observe: 'response', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': clave },
      }).pipe(map(respuesta => {
        const recibo = respuesta.body;
        if (respuesta.status !== 201 || recibo?.version !== 1 || !Number.isInteger(recibo.operacionId) || recibo.operacionId <= 0 ||
            !recibo.guia || !Number.isInteger(recibo.guia.id) || recibo.guia.id <= 0 || recibo.guia.numeroGuia !== datos.numeroGuia ||
            recibo.guia.clienteId !== datos.clienteId || recibo.guia.fechaEntrega !== datos.fechaEntrega) throw new Error('No se pudo confirmar el registro');
        this.recordar({ modo: 'numero', numero: recibo.guia.numeroGuia, clienteId: null, page: 0 });
        this.confirmacion = { id: recibo.guia.id, mensaje: 'Guía registrada correctamente.' };
        return recibo;
      }));
    });
  }
  recordar(consulta: ConsultaGuias): void { this.consulta = { ...consulta }; }
  recuperar(): ConsultaGuias { return { ...this.consulta }; }
  puedeVerHistorial(): boolean { return ['ADMINISTRADOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? ''); }
  private consultar<T>(ruta: string, params: Record<string, string | number> = {}, administrativo = false) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? '') ||
          (administrativo && !this.puedeVerHistorial())) return throwError(() => new HttpErrorResponse({ status: 403 }));
      return this.http.get<T>(ruta, { params });
    });
  }
  obtener(id: number) {
    return this.consultar<GuiaDetalle>(`/api/guias/${id}`).pipe(map(g => {
      if (!esGuia(g) || g.id !== id || !Number.isSafeInteger(g.version) || g.version < 0 ||
          typeof g.importeInicial !== 'number' || !Number.isFinite(g.importeInicial) || typeof g.origen !== 'string') throw new Error('Detalle de guía inesperado');
      return g;
    }));
  }
  historial(clienteId: number, guiaId: number, page: number) {
    return this.consultar<HistorialGuia>(`/api/admin/clientes/${clienteId}/movimientos-guias`, { guiaId, page, size: 20 }, true).pipe(map(h => {
      if (!h || h.clienteId !== clienteId || h.filtros?.guiaId !== guiaId || h.zonaNegocio !== 'America/Lima' ||
          h.movimientos?.page !== page || h.movimientos.size !== 20 || typeof h.movimientos.hasNext !== 'boolean' ||
          !Array.isArray(h.movimientos.contenido) || !h.movimientos.contenido.every(m => m.guiaId === guiaId)) throw new Error('Historial de guía inesperado');
      return h;
    }));
  }
  porNumero(numero: string) {
      return this.consultar<unknown>('/api/guias', { numero }).pipe(map(g => {
        if (!esGuia(g) || g.numeroGuia !== numero) throw new Error('Respuesta de guía inesperada');
        return g;
      }));
  }
  porCliente(id: number, page: number) {
    return this.clientes.guias(id, page).pipe(map(pagina => {
      if (!pagina || !Array.isArray(pagina.content) || pagina.page !== page || pagina.size !== 20 ||
          typeof pagina.hasNext !== 'boolean' || pagina.content.length > 20 ||
          !pagina.content.every(g => esGuia(g) && g.clienteId === id)) throw new Error('Página de guías inesperada');
      return pagina;
    }));
  }
}
