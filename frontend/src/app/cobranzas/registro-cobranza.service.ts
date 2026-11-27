import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { RegistroCobranza, jsonCobranza, leerCredito, leerGuiasParaCobro, leerConsultaPagos, leerPagoActual, leerReciboCobranza } from './registro-cobranza.model';

@Injectable({ providedIn: 'root' })
export class RegistroCobranzaService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  permitido(): boolean { return this.auth.estaAutenticado() && ['ADMINISTRADOR', 'VENDEDOR'].includes(this.auth.usuario()?.rol ?? ''); }
  private autorizado<T>(accion: () => Observable<T>): Observable<T> {
    return defer(() => this.permitido() ? accion() : throwError(() => new HttpErrorResponse({ status: this.auth.estaAutenticado() ? 403 : 401 })));
  }
  registrar(datos: Readonly<RegistroCobranza>, clave: string) {
    return this.autorizado(() => {
      const actorId = this.auth.usuario()!.id;
      return this.http.post('/api/cobranzas', jsonCobranza(datos), { observe: 'response', responseType: 'text',
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': clave } }).pipe(map(r => {
        if (r.status !== 201 || !r.body) throw new Error('No se pudo confirmar la cobranza');
        return leerReciboCobranza(r.body, datos, actorId);
      }));
    });
  }
  guias(clienteId: number, page: number) {
    return this.autorizado(() => this.http.get(`/api/clientes/${clienteId}/guias`, { responseType: 'text', params: { page, size: 20 } }).pipe(map(j => leerGuiasParaCobro(j, clienteId, page))));
  }
  credito(clienteId: number) {
    return this.autorizado(() => this.http.get(`/api/clientes/${clienteId}/credito`, { responseType: 'text', params: { page: 0, size: 20 } }).pipe(map(j => leerCredito(j, clienteId))));
  }
  recientes(clienteId: number) {
    return this.autorizado(() => this.http.get(`/api/clientes/${clienteId}/cobranzas`, { responseType: 'text', params: { page: 0, size: 20 } }).pipe(map(j => leerConsultaPagos(j, clienteId))));
  }
  actual(clienteId: number, cobranzaId: number, pagoId: number) {
    return this.autorizado(() => this.http.get(`/api/cobranzas/${cobranzaId}`, { responseType: 'text' }).pipe(map(j => leerPagoActual(j, clienteId, cobranzaId, pagoId))));
  }
}
