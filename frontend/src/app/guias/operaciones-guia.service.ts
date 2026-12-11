import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ComandoGuia, GuiaFinanciera, ResultadoGuia, TipoOperacionGuia, jsonComandoGuia, leerGuiaFinanciera, leerReciboGuia } from './operacion-guia.model';

type IdentidadGuia = Pick<GuiaFinanciera, 'estado' | 'operacionAnulacionId' | 'vendedorId' | 'origen'>;
@Injectable({ providedIn: 'root' })
export class OperacionesGuiaService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  private resultado: ResultadoGuia | null = null;
  constructor() { this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => this.resultado = null); }
  perfilPermitido(tipo: TipoOperacionGuia): boolean {
    const rol = this.auth.usuario()?.rol;
    return this.auth.estaAutenticado() && (rol === 'ADMINISTRADOR' || (tipo === 'importe' && rol === 'VENDEDOR'));
  }
  permitido(tipo: TipoOperacionGuia, guia: IdentidadGuia): boolean {
    return this.perfilPermitido(tipo) && guia.estado === 'VIGENTE' && guia.operacionAnulacionId === null &&
      (this.auth.usuario()?.rol === 'ADMINISTRADOR' || (guia.origen !== 'HISTORICA' && this.auth.usuario()?.id === guia.vendedorId));
  }
  obtener(id: number, tipo: TipoOperacionGuia) {
    return defer(() => {
      if (!this.perfilPermitido(tipo)) return throwError(() => new HttpErrorResponse({ status: this.auth.estaAutenticado() ? 403 : 401 }));
      return this.http.get(`/api/guias/${id}`, { responseType: 'text' }).pipe(map(texto => {
        const guia = leerGuiaFinanciera(texto); if (guia.id !== id) throw new Error('Guía inesperada'); return guia;
      }));
    });
  }
  ejecutar(tipo: TipoOperacionGuia, base: GuiaFinanciera, comando: Readonly<ComandoGuia>, clave: string) {
    return defer(() => {
      if (!this.permitido(tipo, base)) return throwError(() => new HttpErrorResponse({ status: this.auth.estaAutenticado() ? 403 : 401 }));
      const actorId = this.auth.usuario()!.id;
      return this.http.request(tipo === 'importe' ? 'PATCH' : 'POST', tipo === 'importe' ? `/api/guias/${base.id}/importe` : `/api/admin/guias/${base.id}/anulacion`, {
        body: jsonComandoGuia(tipo, comando), responseType: 'text', observe: 'response',
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': clave },
      }).pipe(map(respuesta => {
        if (respuesta.status !== (tipo === 'importe' ? 200 : 201) || !respuesta.body) throw new Error('No se pudo confirmar la operación');
        const resultado = leerReciboGuia(respuesta.body, tipo, base, comando, actorId);
        this.resultado = resultado; return resultado;
      }));
    });
  }
  tomarResultado(id: number): ResultadoGuia | null {
    const resultado = this.resultado?.guiaId === id ? this.resultado : null; this.resultado = null; return resultado;
  }
}
