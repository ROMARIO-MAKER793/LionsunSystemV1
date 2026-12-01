import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Subject, defer, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Rango } from './periodo';

// Proyecciones de los DTO reales. No se recalculan importes en el navegador.
export interface Resumen {
  periodo: Rango;
  ventasPorEntrega: { importeVigenteActual: number; cantidadGuiasEntregadas: number };
  cobranzasPeriodo: { neto: number };
  saldosActuales: { deudaTotal: number; clientesConDeuda: number };
  consultadoEn: string; zonaNegocio: string;
}
export interface Tramo { tramo: string; importePendiente: number; cantidadGuiasPendientes: number }
export interface UltimoPagoReal { fechaPago: string; cantidadPagosEnFecha: number; cantidadRevertidosEnFecha: number }
export interface Deudores {
  totales: { tramos: Tramo[] };
  clientes: { contenido: { clienteId: number; nombre: string; deudaPendienteTotal: number; ultimoPagoReal?: UltimoPagoReal | null }[] };
}
export interface Movimientos {
  movimientos: { contenido: { tipo: string; referenciaId: number; codigoPago: string; fechaEfectiva: string;
    cliente: { nombre: string }; importeNeto: number; estadoPagoActual: string }[] };
}
@Injectable({ providedIn: 'root' })
export class InicioService {
  private readonly cambios = new Subject<void>();
  readonly datosInvalidados = this.cambios.asObservable();
  // Las futuras escrituras comerciales deben llamar aqui tras confirmar exito.
  invalidarDatos(): void { this.cambios.next(); }
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  private consultar<T>(ruta: string, params: Record<string, string>) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!['ADMINISTRADOR', 'LECTOR'].includes(this.auth.usuario()!.rol)) return throwError(() => new HttpErrorResponse({ status: 403 }));
      return this.http.get<T>(`/api/admin/reportes/${ruta}`, { params });
    });
  }
  resumen(rango: Rango) { return this.consultar<Resumen>('resumen', { ...rango }); }
  deudores() { return this.consultar<Deudores>('deudores', { orden: 'DEUDA', page: '0', size: '5' }); }
  movimientos(rango: Rango) { return this.consultar<Movimientos>('cobranzas', { ...rango, page: '0', size: '5' }); }
}
