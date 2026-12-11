import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { decimal, entero, fecha, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';

export const tiposAjuste = { INICIAL:'Creación de guía', APERTURA_HISTORICA:'Apertura histórica', CORRECCION_CARGO:'Aumento de importe', CORRECCION_ABONO:'Reducción de importe', ANULACION:'Anulación de guía' };
const operaciones = { INICIAL:'REGISTRAR_GUIA', APERTURA_HISTORICA:'REGISTRAR_APERTURA_HISTORICA', CORRECCION_CARGO:'CORREGIR_IMPORTE_GUIA', CORRECCION_ABONO:'CORREGIR_IMPORTE_GUIA', ANULACION:'ANULAR_GUIA' };
export interface AjusteGuia { ajusteId:number; tipo:keyof typeof tiposAjuste; guiaId:number; numeroGuia:string; monto:string; variacionObligacion:string; fechaEfectiva:string; operacionId:number; tipoOperacion:string; secuencia:number; actor:{id:number;nombre:string}; registradoEn:string; motivo:string|null }
export interface HistorialAjustes { clienteId:number; filtros:{guiaId:number|null}; movimientos:{contenido:AjusteGuia[];page:number;size:number;totalElementos:number;totalPaginas:number;hasNext:boolean}; consultadoEn:string;zonaNegocio:string }
export function leerAjustes(raw:string, clienteId:number, guiaId:number|null, page:number):HistorialAjustes {
  const r=jsonExacto(raw),f=objeto(r['filtros']),p=objeto(r['movimientos']);
  if(entero(r['clienteId'])!==clienteId || (f['guiaId']===null?null:entero(f['guiaId']))!==guiaId || r['zonaNegocio']!=='America/Lima' || entero(p['page'],0)!==page || entero(p['size'])!==20 || !Array.isArray(p['contenido']) || p['contenido'].length>20 || typeof p['hasNext']!=='boolean')return invalido();
  const contenido=p['contenido'].map(v=>{
    const m=objeto(v),actor=objeto(m['actor']),tipo=texto(m['tipo']) as keyof typeof tiposAjuste;
    if(!Object.hasOwn(tiposAjuste,tipo)||m['tipoOperacion']!==operaciones[tipo])return invalido();
    const monto=decimal(m['monto']),variacionObligacion=decimal(m['variacionObligacion'],true),id=entero(m['guiaId']),numeroGuia=texto(m['numeroGuia']);
    const motivo=m['motivo']===null?null:texto(m['motivo']);
    if(monto==='0.00'||variacionObligacion!==(['INICIAL','APERTURA_HISTORICA','CORRECCION_CARGO'].includes(tipo)?monto:'-'+monto)||!/^\d{6}$/.test(numeroGuia)||(guiaId!==null&&id!==guiaId)||(tipo!=='INICIAL'&&!motivo?.trim()))return invalido();
    return {ajusteId:entero(m['ajusteId']),tipo,guiaId:id,numeroGuia,monto,variacionObligacion,fechaEfectiva:fecha(m['fechaEfectiva']),operacionId:entero(m['operacionId']),tipoOperacion:texto(m['tipoOperacion']),secuencia:entero(m['secuencia']),actor:{id:entero(actor['id']),nombre:texto(actor['nombre'])},registradoEn:instante(m['registradoEn']),motivo};
  });
  return {clienteId,filtros:{guiaId},movimientos:{contenido,page,size:20,totalElementos:entero(p['totalElementos'],0,Number.MAX_SAFE_INTEGER),totalPaginas:entero(p['totalPaginas'],0,Number.MAX_SAFE_INTEGER),hasNext:p['hasNext']},consultadoEn:instante(r['consultadoEn']),zonaNegocio:'America/Lima'};
}
@Injectable({providedIn:'root'})
export class MovimientosService {
  private readonly http=inject(HttpClient);
  private readonly auth=inject(AutenticacionService);
  permitido(){return ['ADMINISTRADOR','LECTOR'].includes(this.auth.usuario()?.rol??'');}
  private get(ruta:string,params:Record<string,string|number>){return defer(()=>{
    if(!this.auth.estaAutenticado())return throwError(()=>new HttpErrorResponse({status:401}));
    if(!this.permitido())return throwError(()=>new HttpErrorResponse({status:403}));
    return this.http.get(ruta,{params,responseType:'text'});
  });}
  listar(clienteId:number,guiaId:number|null,page:number){return this.get(`/api/admin/clientes/${clienteId}/movimientos-guias`,{page,size:20,...guiaId===null?{}:{guiaId}}).pipe(map(raw=>leerAjustes(raw,clienteId,guiaId,page)));}
  buscarGuia(numero:string,clienteId:number){return this.get('/api/guias',{numero}).pipe(map(raw=>{
    const g=jsonExacto(raw);if(entero(g['clienteId'])!==clienteId)throw new Error('OTRO_CLIENTE');
    if(texto(g['numeroGuia'])!==numero)return invalido();return {id:entero(g['id']),numero};
  }));}
}
