import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { decimal, entero, fecha, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';

export function leerPagoReversible(json: string, id: number) {
  const r=jsonExacto(json), p=objeto(r['pago']), c=objeto(r['cliente']);
  const estado=texto(p['estado']);
  if(entero(r['cobranzaId'])!==id||!['VIGENTE','REVERTIDO'].includes(estado))return invalido();
  const monto=decimal(p['monto']);if(monto==='0.00')return invalido();
  return {cobranzaId:id,clienteId:entero(c['id']),cliente: texto(c['nombre']),pagoId:entero(p['pagoId']),codigo:texto(p['codigoPago']),
    monto,metodo:texto(p['metodoPago']),fecha:fecha(p['fechaPago']),estado};
}
export type PagoReversible=ReturnType<typeof leerPagoReversible>;
export function leerReversion(json:string,base:PagoReversible){
  const r=jsonExacto(json);
  if(entero(r['versionContrato'])!==1||entero(r['pagoId'])!==base.pagoId||decimal(r['montoRevertido'])!==base.monto||!Array.isArray(r['aplicaciones']))return invalido();
  const aplicaciones=r['aplicaciones'].map(v=>{const a=objeto(v),monto=decimal(a['montoCompensado']);if(monto==='0.00')return invalido();
    return {aplicacionId:entero(a['aplicacionId']),compensacionId:entero(a['compensacionId']),guiaId:entero(a['guiaId']),monto,saldo:decimal(a['saldoPendiente'])};});
  if(new Set(aplicaciones.map(a=>a.aplicacionId)).size!==aplicaciones.length||new Set(aplicaciones.map(a=>a.compensacionId)).size!==aplicaciones.length||
    aplicaciones.reduce((s,a)=>s+BigInt(a.monto.replace('.','')),0n)>BigInt(base.monto.replace('.','')))return invalido();
  return {operacionId:entero(r['operacionId']),reversionId:entero(r['reversionId']),monto:decimal(r['montoRevertido']),fecha:fecha(r['fechaEfectiva']),registradoEn:instante(r['registradoEn']),aplicaciones};
}
export type ReciboReversion=ReturnType<typeof leerReversion>;
@Injectable({providedIn:'root'})
export class ReversionPagoService {
  private readonly http=inject(HttpClient);private readonly auth=inject(AutenticacionService);
  permitido():boolean{return this.auth.estaAutenticado()&&this.auth.usuario()?.rol==='ADMINISTRADOR';}
  obtener(id:number){return defer(()=>this.permitido()?this.http.get(`/api/cobranzas/${id}`,{responseType:'text'}).pipe(map(j=>leerPagoReversible(j,id))):throwError(()=>new HttpErrorResponse({status:this.auth.estaAutenticado()?403:401})));}
  revertir(base:Readonly<PagoReversible>,motivo:string,clave:string){
    return defer(()=>{
      if(!this.permitido())return throwError(()=>new HttpErrorResponse({status:this.auth.estaAutenticado()?403:401}));
      if(!motivo.trim()||motivo.length>1000)throw new Error('Motivo inválido');
      // Solo motivo: el monto íntegro y el actor los resuelve el backend.
      return this.http.post(`/api/admin/pagos/${base.pagoId}/reversion`,JSON.stringify({motivo}),{responseType:'text',observe:'response',headers:{'Content-Type':'application/json','Idempotency-Key':clave}}).pipe(map(r=>{
        if(r.status!==201||!r.body)throw new Error('Reversión no confirmada');return leerReversion(r.body,base);
      }));
    });
  }
}
