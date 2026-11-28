import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ConsultaIngresos } from './ingresos.model';
import { rangoValido } from '../inicio/periodo';
export const cabeceraCsv='Fecha efectiva;Tipo;Cliente ID;Cliente;Método;Cobrador ID;Cobrador;Pago ID;Código pago;Cobranza ID;Importe original PEN;Efecto PEN;Estado actual;Fecha pago original;Operación ID;Actor ID;Actor;Registro UTC;Referencia';
export function validarCsv(datos:ArrayBuffer,filas:string|null):Blob {
  const b=new Uint8Array(datos);if(b.length>8_000_000||b[0]!==239||b[1]!==187||b[2]!==191||!filas||!/^\d+$/.test(filas)||Number(filas)>1000)throw Error('Archivo inválido');
  const s=new TextDecoder('utf-8',{fatal:true}).decode(b);if(!s.startsWith(cabeceraCsv+'\r\n')||!s.endsWith('\r\n'))throw Error('Archivo incompleto');
  let entre=false,columnas=1,registros=0;
  for(let i=0;i<s.length;i++){
    if(s[i]==='"'){if(entre&&s[i+1]==='"')i++;else entre=!entre;}
    else if(!entre&&s[i]===';')columnas++;
    else if(!entre&&s[i]==='\r'&&s[i+1]==='\n'){if(columnas!==19)throw Error('Columnas inválidas');registros++;columnas=1;i++;}
  }
  if(entre||registros!==Number(filas)+1)throw Error('Archivo incompleto');
  return new Blob([datos],{type:'text/csv;charset=utf-8'});
}
@Injectable({providedIn:'root'})
export class ExportarCobranzas {
  private readonly http=inject(HttpClient);private readonly auth=inject(AutenticacionService);
  permitido(){return this.auth.usuario()?.rol==='ADMINISTRADOR';}
  obtener(c:ConsultaIngresos){const f={...c};return defer(()=>{
    if(!this.auth.estaAutenticado())return throwError(()=>new HttpErrorResponse({status:401}));
    if(!this.permitido())return throwError(()=>new HttpErrorResponse({status:403}));
    if(!rangoValido(f)||Date.parse(f.hasta)-Date.parse(f.desde)>30*86400000)return throwError(()=>new HttpErrorResponse({status:400}));
    const params:Record<string,string|number>={desde:f.desde,hasta:f.hasta};
    if(f.clienteId!==null)params['clienteId']=f.clienteId;if(f.metodoPago!==null)params['metodoPago']=f.metodoPago;if(f.cobradorId!==null)params['cobradorId']=f.cobradorId;
    return this.http.get('/api/admin/reportes/cobranzas/exportacion',{params,responseType:'arraybuffer',observe:'response'}).pipe(map(r=>{
      if(r.status!==200||!r.body||!r.headers.get('Content-Type')?.toLowerCase().startsWith('text/csv')||!r.headers.get('Content-Disposition')?.startsWith('attachment;'))throw Error('Respuesta inesperada');
      return validarCsv(r.body,r.headers.get('X-Export-Rows'));
    }));
  });}
  descargar(blob:Blob,nombre:string){const url=URL.createObjectURL(blob);try{const a=document.createElement('a');a.href=url;a.download=nombre;a.click();}finally{setTimeout(()=>URL.revokeObjectURL(url),1000);}}
}
