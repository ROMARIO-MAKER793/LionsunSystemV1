import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { decimal, entero, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';

export interface EmpresaBodySecret { clienteId: number; razonSocial: string; documento: string; deudaPendiente: string; creditoDisponible: string }
export interface ResumenBodySecret { codigo: 'BODY_SECRET'; nombre: 'Body Secret'; moneda: 'PEN'; consultadoEn: string; empresas: EmpresaBodySecret[]; deudaTotal: string }
export function leerBodySecret(raw: string): ResumenBodySecret {
  const r = jsonExacto(raw);
  if (r['codigo'] !== 'BODY_SECRET' || r['nombre'] !== 'Body Secret' || r['moneda'] !== 'PEN' || !Array.isArray(r['empresas']) || r['empresas'].length !== 4) return invalido();
  const empresas = r['empresas'].map(v => {
    const e = objeto(v), razonSocial = texto(e['razonSocial']), documento = texto(e['documento']);
    if (!razonSocial.trim() || !/^[0-9]{11}$/.test(documento)) return invalido();
    return { clienteId: entero(e['clienteId']), razonSocial, documento, deudaPendiente: decimal(e['deudaPendiente']), creditoDisponible: decimal(e['creditoDisponible']) };
  });
  const deudaTotal = decimal(r['deudaTotal']);
  if (new Set(empresas.map(e => e.clienteId)).size !== 4 || new Set(empresas.map(e => e.documento)).size !== 4 ||
      empresas.reduce((s, e) => s + BigInt(e.deudaPendiente.replace('.', '')), 0n) !== BigInt(deudaTotal.replace('.', ''))) return invalido();
  return { codigo: 'BODY_SECRET', nombre: 'Body Secret', moneda: 'PEN', consultadoEn: instante(r['consultadoEn']), empresas, deudaTotal };
}

@Injectable({ providedIn: 'root' })
export class BodySecretService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  permitido() { return ['ADMINISTRADOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? ''); }
  consultar() {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!this.permitido()) return throwError(() => new HttpErrorResponse({ status: 403 }));
      return this.http.get('/api/admin/reportes/body-secret', { responseType: 'text' }).pipe(map(leerBodySecret));
    });
  }
}
