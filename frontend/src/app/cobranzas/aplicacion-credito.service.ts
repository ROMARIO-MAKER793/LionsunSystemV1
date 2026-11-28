import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { importeCanonico } from '../guias/registro-guia.model';
import { leerGuiaFinanciera } from '../guias/operacion-guia.model';
import { decimal, entero, fecha, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';
export interface ComandoCredito { guiaId: number; monto: string; motivo: string }
export function leerAplicacion(json: string, clienteId: number, d: Readonly<ComandoCredito>, actorId: number) {
  const r = jsonExacto(json);
  if (entero(r['versionContrato']) !== 1 || entero(r['clienteId']) !== clienteId || entero(r['guiaId']) !== d.guiaId ||
      entero(r['actorId']) !== actorId || texto(r['motivo']) !== d.motivo || decimal(r['importeTotalAplicado']) !== d.monto || !Array.isArray(r['aplicaciones']) || !r['aplicaciones'].length) return invalido();
  const aplicaciones = r['aplicaciones'].map((v, i) => {
    const a = objeto(v), importeAplicado = decimal(a['importeAplicado']);
    if (entero(a['secuencia']) !== i + 1 || importeAplicado === '0.00') return invalido();
    return { aplicacionId: entero(a['aplicacionId']), pagoId: entero(a['pagoId']), codigoPago: texto(a['codigoPago']), importeAplicado };
  });
  if (new Set(aplicaciones.map(a=>a.aplicacionId)).size !== aplicaciones.length || aplicaciones.reduce((s,a)=>s+BigInt(a.importeAplicado.replace('.','')),0n) !== BigInt(d.monto.replace('.',''))) return invalido();
  return { operacionId: entero(r['operacionId']), fechaEfectiva: fecha(r['fechaEfectiva']), registradoEn: instante(r['registradoEn']),
    monto: decimal(r['importeTotalAplicado']), creditoRestante: decimal(r['creditoRestante']), saldoGuia: decimal(r['saldoGuia']), aplicaciones };
}
export type ReciboCredito = ReturnType<typeof leerAplicacion>;
@Injectable({ providedIn: 'root' })
export class AplicacionCreditoService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  permitido(): boolean { return this.auth.estaAutenticado() && ['ADMINISTRADOR','VENDEDOR'].includes(this.auth.usuario()?.rol ?? ''); }
  aplicar(clienteId: number, datos: Readonly<ComandoCredito>, clave: string) {
    return defer(() => {
      if (!this.permitido()) return throwError(()=>new HttpErrorResponse({status:this.auth.estaAutenticado()?403:401}));
      const monto = importeCanonico(datos.monto);
      if (!monto || !Number.isInteger(datos.guiaId) || datos.guiaId<=0 || !datos.motivo.trim() || datos.motivo.length>1000) throw new Error('Comando inválido');
      const body=JSON.stringify({guiaId:datos.guiaId,motivo:datos.motivo}).slice(0,-1)+',"monto":'+monto+'}';
      const actorId=this.auth.usuario()!.id;
      return this.http.post(`/api/clientes/${clienteId}/credito/aplicaciones`,body,{responseType:'text',observe:'response',headers:{'Content-Type':'application/json','Idempotency-Key':clave}}).pipe(map(r=>{
        if(r.status!==201 || !r.body) throw new Error('Recibo no confirmado'); return leerAplicacion(r.body,clienteId,datos,actorId);
      }));
    });
  }
  guia(id: number) { return this.http.get(`/api/guias/${id}`,{responseType:'text'}).pipe(map(j=>{const g=leerGuiaFinanciera(j);if(g.id!==id)return invalido();return g;})); }
}
