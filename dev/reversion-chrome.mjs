import { simulacionRegistroCobranza } from './cobranzas-registro-chrome.mjs';
export function simulacionReversion(){
 const base=simulacionRegistroCobranza();base.perfil('ADMINISTRADOR');
 let revertido=false,token='',anterior=null;const intentos=[],fallos=[];
 const pago=()=>({cobranzaId:91,cliente:{id:50,nombre:'UX054 solo simulación'},responsable:{id:1,nombre:'Prueba'},registradoEn:'2026-11-28T12:00:00Z',pago:{pagoId:92,codigoPago:'PAGO-UX054-FIXTURE',monto:80,metodoPago:'EFECTIVO',fechaPago:'2026-11-27',estado:revertido?'REVERTIDO':'VIGENTE',reversion:revertido?{reversionId:99,motivo:'Ensayo Chrome',actorNombre:'Administrador',fechaEfectiva:'2026-11-28'}:null,aplicaciones:[]}});
 const recibo={versionContrato:1,operacionId:900,reversionId:99,pagoId:92,montoRevertido:80,fechaEfectiva:'2026-11-28',registradoEn:'2026-11-28T12:00:00Z',aplicaciones:[{aplicacionId:1,compensacionId:2,guiaId:120,montoCompensado:60,saldoPendiente:100}]};
 const devolver=v=>({status:200,body:JSON.stringify(v)});
 function responder(r,u){
  const path=u.pathname;
  if(r.method==='GET'){
   if(path==='/api/cobranzas/91')return devolver(pago());
   if(path==='/api/clientes/50/cobranzas')return devolver({content:[pago()],page:0,size:20,hasNext:false});
   if(path==='/api/clientes/50/credito')return devolver({clienteId:50,creditoDisponibleTotal:revertido?0:20});
   if(path==='/api/clientes/50/guias')return devolver({content:[{id:120,clienteId:50,numeroGuia:'000054',importeVigente:100,saldoPendiente:revertido?100:40,fechaEntrega:'2026-01-01',estado:'VIGENTE'}],page:0,size:20,hasNext:false});
   const respuesta=base.responder(r,u);if(path==='/api/auth/csrf')token=JSON.parse(respuesta.body).token;return respuesta;
  }
  if(r.method==='POST'&&path==='/api/admin/pagos/92/reversion'){
   const header=n=>Object.entries(r.headers).find(([k])=>k.toLowerCase()===n.toLowerCase())?.[1];
   const i={key:header('Idempotency-Key'),body:r.postData,token:header('X-XSRF-TOKEN')};intentos.push(i);
   if(!i.key||i.token!==token||r.postData!=='{"motivo":"Ensayo Chrome"}')fallos.push('Protección/cuerpo inválidos');
   if(!revertido){revertido=true;anterior=i;return {perderRespuesta:true};}
   if(i.key!==anterior.key||i.body!==anterior.body||i.token===anterior.token)fallos.push('Replay modificado');
   return {status:201,body:JSON.stringify(recibo)};
  }
  if(path==='/api/auth/logout')return base.responder(r,u);
  fallos.push('Escritura inesperada '+path);return {status:405,body:'{}'};
 }
 async function ejecutar({comando,evaluar,esperar,assert}){
  await comando('Page.navigate',{url:'http://localhost:4200/app/cobranzas'});
  await esperar(()=>evaluar("!!document.querySelector('#cobranza-cliente')"));
  await evaluar("{const e=document.querySelector('#cobranza-cliente');e.value='UX';e.dispatchEvent(new Event('input'));document.querySelector('app-cobranzas form').requestSubmit();}");
  await esperar(()=>evaluar("!!document.querySelector('app-cobranzas .clientes button')"));await evaluar("document.querySelector('app-cobranzas .clientes button').click()");
  await esperar(()=>evaluar("!!document.querySelector('a[href=\"/app/cobranzas/91/revertir\"]')"));await evaluar("document.querySelector('a[href=\"/app/cobranzas/91/revertir\"]').click()");
  await esperar(()=>evaluar("!!document.querySelector('#reversion-motivo') && document.querySelector('app-reversion-pago').textContent.includes('S/ 80.00')"));
  const click=t=>evaluar(`[...document.querySelectorAll('app-reversion-pago button')].find(b=>b.textContent.trim()===${JSON.stringify(t)}).click()`);
  await click('Revertir pago completo');assert(await evaluar("document.querySelector('app-reversion-pago .error').textContent.includes('motivo')"),'Motivo no obligatorio');
  for(const width of [1280,375,320]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Formulario desborda');}
  await evaluar("{const e=document.querySelector('#reversion-motivo');e.value='Ensayo Chrome';e.dispatchEvent(new Event('input'));document.querySelector('#reversion-confirmar').focus();}");
  await comando('Input.dispatchKeyEvent',{type:'keyDown',key:' ',code:'Space',windowsVirtualKeyCode:32});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:' ',code:'Space',windowsVirtualKeyCode:32});
  assert(await evaluar("document.querySelector('#reversion-confirmar').checked"),'Confirmación por teclado falló');
  await evaluar("document.querySelector('app-reversion-pago form').requestSubmit();document.querySelector('app-reversion-pago form').requestSubmit()");
  await esperar(()=>evaluar("document.querySelector('app-reversion-pago .error')?.textContent.includes('No se pudo confirmar')"));assert(intentos.length===1,'Doble envío');
  await click('Consultar estado sin reenviar');await esperar(()=>evaluar("document.querySelector('app-reversion-pago').textContent.includes('REVERTIDO')"));
  assert(await evaluar("!document.querySelector('.recibo') && document.querySelector('fieldset').disabled"),'GET adoptó éxito');
  await esperar(()=>evaluar("![...document.querySelectorAll('button')].find(b=>b.textContent.trim()==='Reintentar mismo intento').disabled"));await click('Reintentar mismo intento');
  await esperar(()=>evaluar("document.querySelector('.recibo')?.textContent.includes('Reversión confirmada') && document.querySelector('app-reversion-pago').textContent.includes('REVERTIDO')"));
  assert(await evaluar("document.querySelector('.recibo').textContent.includes('60.00') && document.querySelector('.recibo').textContent.includes('100.00')"),'Compensación/saldo no mostrado');
  for(const width of [1280,375,320]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Recibo desborda');}
  for(const rol of ['VENDEDOR','LECTOR']){base.perfil(rol);await comando('Page.navigate',{url:'http://localhost:4200/app/cobranzas/91/revertir'});await esperar(()=>evaluar("document.querySelector('app-reversion-pago')?.textContent.includes('Solo ADMINISTRADOR')"));assert(await evaluar("!document.querySelector('app-reversion-pago form')"),'Rol abrió formulario');}
  await evaluar("[...document.querySelectorAll('button')].find(b=>b.textContent.trim()==='Cerrar sesión').click()");await esperar(()=>evaluar("location.pathname==='/login'"));
  assert(intentos.length===2&&fallos.length===0,'Reversiones o rutas inesperadas');assert(await evaluar('localStorage.length===0&&sessionStorage.length===0'),'Persistencia financiera');
  console.log(JSON.stringify({resultado:'OK',reversion_pagos:true,transporte:'HTTP simulado sin backend/SQL',reversiones_simuladas:1,intentos:2,viewports:[1280,375,320]}));
 }
 return {responder,ejecutar};
}
