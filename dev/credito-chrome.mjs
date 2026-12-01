import { simulacionRegistroCobranza } from './cobranzas-registro-chrome.mjs';
export function simulacionCredito(){
 const base=simulacionRegistroCobranza(),intentos=[],fallos=[];let confirmado=false,anterior=null;
 const respuesta={versionContrato:1,operacionId:90,clienteId:50,guiaId:120,actorId:1,motivo:'Ensayo Chrome',fechaEfectiva:'2026-11-27',registradoEn:'2026-11-27T12:00:00Z',importeTotalAplicado:10,creditoRestante:20,saldoGuia:90,aplicaciones:[{aplicacionId:70,pagoId:80,codigoPago:'PAGO-ORIGINAL',secuencia:1,importeAplicado:10}]};
 const devolver=v=>({status:200,body:JSON.stringify(v)});
 function responder(r,u){
  if(r.method==='GET'&&u.pathname==='/api/clientes/50/credito')return devolver({clienteId:50,creditoDisponibleTotal:confirmado?20:30});
  if(r.method==='GET'&&u.pathname==='/api/guias/120')return devolver({id:120,clienteId:50,numeroGuia:'000029',estado:'VIGENTE',fechaEntrega:'2026-01-01',importeVigente:100,saldoPendiente:confirmado?90:100,importeInicial:100,saldoInicial:100,vendedorId:1,cantidadDocenas:1,observaciones:null,origen:'NUEVA',version:3,operacionAnulacionId:null,fechaAnulacion:null});
  if(r.method==='POST'&&u.pathname==='/api/clientes/50/credito/aplicaciones'){
   const header=n=>Object.entries(r.headers).find(([k])=>k.toLowerCase()===n.toLowerCase())?.[1];
   const i={body:r.postData,key:header('Idempotency-Key'),token:header('X-XSRF-TOKEN')};intentos.push(i);
   if(!i.key||!i.token||r.postData!=='{"guiaId":120,"motivo":"Ensayo Chrome","monto":10.00}')fallos.push('Cuerpo/protección incorrectos');
   if(!confirmado){confirmado=true;anterior=i;return {perderRespuesta:true};}
   if(i.key!==anterior.key||i.body!==anterior.body||i.token===anterior.token)fallos.push('Replay no idéntico o CSRF no renovado');
   return {status:201,body:JSON.stringify(respuesta)};
  }
  if(r.method!=='GET'&&u.pathname!=='/api/auth/logout'){fallos.push('Escritura inesperada');return {status:405,body:'{}'};}
  return base.responder(r,u);
 }
 async function ejecutar({comando,evaluar,esperar,assert,capturar}){
  const captura=async(etapa,selector)=>{if(capturar)await capturar({comando,evaluar,assert},etapa,selector);};
  await comando('Page.navigate',{url:'http://localhost:4200/app/cobranzas'});
  await esperar(()=>evaluar("!!document.querySelector('a[href=\"/app/cobranzas/aplicar-credito\"]')"));
  await evaluar("document.querySelector('a[href=\"/app/cobranzas/aplicar-credito\"]').click()");
  await esperar(()=>evaluar("!!document.querySelector('#credito-cliente')"));
  await captura('credito-sin-cliente');
  const click=t=>evaluar(`[...document.querySelectorAll('app-aplicacion-credito button')].find(b=>b.textContent.trim()===${JSON.stringify(t)}).click()`);
  await evaluar("{const e=document.querySelector('#credito-cliente');e.value='UX052';e.dispatchEvent(new Event('input'));}");await click('Buscar');
  await esperar(()=>evaluar("!!document.querySelector('app-aplicacion-credito .clientes button')"));await evaluar("document.querySelector('app-aplicacion-credito .clientes button').click()");
  await esperar(()=>evaluar("!!document.querySelector('app-aplicacion-credito .guias button') && document.querySelector('app-aplicacion-credito').textContent.includes('S/ 30.00')"));
  await captura('credito-cliente-guias');
  await click('Aplicar crédito');assert(await evaluar("document.querySelector('app-aplicacion-credito .error').textContent.includes('Selecciona la guía')"),'Falta mensaje específico');
  await evaluar("document.querySelector('app-aplicacion-credito .guias button').focus()");
  assert(await evaluar("document.activeElement===document.querySelector('app-aplicacion-credito .guias button') && !document.activeElement.disabled"),'Guía sin foco o no seleccionable');
  await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',text:'\r',windowsVirtualKeyCode:13});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});
  await esperar(()=>evaluar("document.querySelector('.guias button')?.getAttribute('aria-pressed')==='true'"));
  await evaluar("{for(const [id,v] of [['credito-monto','10'],['credito-motivo','Ensayo Chrome']]){const e=document.getElementById(id);e.value=v;e.dispatchEvent(new Event('input'));}document.querySelector('#credito-confirmar').click();}");
  await captura('credito-confirmacion','.confirmacion');
  for(const width of [1280,375,320]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Desbordamiento');}
  await evaluar("document.querySelector('app-aplicacion-credito form').requestSubmit();document.querySelector('app-aplicacion-credito form').requestSubmit()");
  await esperar(()=>evaluar("document.querySelector('app-aplicacion-credito .error')?.textContent.includes('Resultado incierto')"));assert(intentos.length===1,'Doble envío');
  await click('Consultar estado sin reenviar');await esperar(()=>evaluar("document.querySelector('app-aplicacion-credito').textContent.includes('S/ 20.00')"));
  assert(await evaluar("!document.querySelector('.recibo') && document.querySelector('fieldset').disabled"),'GET adoptó resultado');
  await esperar(()=>evaluar("![...document.querySelectorAll('button')].find(b=>b.textContent.trim()==='Reintentar mismo intento').disabled"));await click('Reintentar mismo intento');
  await esperar(()=>evaluar("document.querySelector('.recibo')?.textContent.includes('Aplicación confirmada') && document.querySelector('app-aplicacion-credito').textContent.includes('Saldo vigente de la guía consultada: S/ 90.00')"));
  assert(intentos.length===2&&fallos.length===0,'Replay o escritura incorrecta');assert(await evaluar('localStorage.length===0&&sessionStorage.length===0'),'Persistencia financiera');
  console.log(JSON.stringify({resultado:'OK',credito_existente:true,viewports:[1280,375,320],intentos:2,aplicaciones_simuladas:1,sin_cobranzas_nuevas:true}));
 }
 return {responder,ejecutar};
}
