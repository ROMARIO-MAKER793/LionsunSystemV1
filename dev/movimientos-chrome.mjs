import { simulacionRegistroCobranza } from './cobranzas-registro-chrome.mjs';
export function simulacionMovimientos(){
 const base=simulacionRegistroCobranza();base.perfil('ADMINISTRADOR');const peticiones=[],fallos=[];let error=0;
 const tipos=['INICIAL','CORRECCION_CARGO','CORRECCION_ABONO','ANULACION'];
 const filas=tipos.map((tipo,i)=>({ajusteId:i+1,tipo,guiaId:120,numeroGuia:'000029',monto:[100,20,50,70][i],variacionObligacion:[100,20,-50,-70][i],fechaEfectiva:'2026-11-27',operacionId:90+i,tipoOperacion:['REGISTRAR_GUIA','CORREGIR_IMPORTE_GUIA','CORREGIR_IMPORTE_GUIA','ANULAR_GUIA'][i],secuencia:i+1,actor:{id:7+i,nombre:'Responsable '+i},registradoEn:'2026-11-29T04:30:00Z',motivo:i?'Ensayo de movimiento':null})).reverse();
 const respuesta=(v,status=200)=>({status,body:JSON.stringify(v)});
 function responder(r,u){peticiones.push({metodo:r.method,path:u.pathname});
  if(r.method==='GET'&&u.pathname==='/api/admin/clientes/50/movimientos-guias'){
   if(error){const e=error;error=0;return respuesta({},e);}
   const guiaId=u.searchParams.has('guiaId')?120:null,page=Number(u.searchParams.get('page'));
   return respuesta({clienteId:50,filtros:{guiaId},movimientos:{contenido:filas,page,size:20,totalElementos:4,totalPaginas:1,hasNext:false},consultadoEn:'2026-11-29T04:30:00Z',zonaNegocio:'America/Lima'});
  }
  if(r.method==='GET'&&u.pathname==='/api/guias')return respuesta({id:120,clienteId:50,numeroGuia:'000029'});
  if(u.pathname.startsWith('/api/auth/')||r.method==='GET'&&u.pathname==='/api/clientes')return base.responder(r,u);
  fallos.push('Solicitud inesperada '+u.pathname);return respuesta({},405);
 }
 async function ejecutar({comando,evaluar,esperar,assert,capturar}){
  const captura=async(etapa,selector)=>{if(capturar)await capturar({comando,evaluar,esperar,assert},etapa,selector);};
  await comando('Page.navigate',{url:'http://localhost:4200/app/reportes/movimientos'});await esperar(()=>evaluar("!!document.querySelector('#mov-cliente')"));
  assert(!peticiones.some(p=>p.path.includes('movimientos-guias')),'Historial sin selección');
  await captura('movimientos-busqueda');
  await evaluar("{const e=document.querySelector('#mov-cliente');e.value='Cliente';e.dispatchEvent(new Event('input'));document.querySelector('app-movimientos form').requestSubmit();}");
  await esperar(()=>evaluar("!!document.querySelector('app-movimientos .clientes button')"));await evaluar("document.querySelector('app-movimientos .clientes button').focus()");
  await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13,text:'\r'});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});
  await esperar(()=>evaluar("document.querySelectorAll('app-movimientos tbody tr').length===4"));
  assert(await evaluar("document.querySelector('app-movimientos tbody').textContent.includes('S/ -50.00') && document.querySelector('app-movimientos tbody').textContent.includes('28/11/2026 23:30:00')"),'Signo o registro Lima incorrectos');
  await captura('movimientos-ajustes');
  const click=t=>evaluar(`[...document.querySelectorAll('app-movimientos button')].find(b=>b.textContent.trim()===${JSON.stringify(t)}).click()`);
  await evaluar("{const e=document.querySelector('#mov-guia');e.value='000029';e.dispatchEvent(new Event('input'));}");await click('Filtrar guía');await esperar(()=>evaluar("document.querySelector('app-movimientos').textContent.includes('Filtro aplicado: Guía 000029') && document.querySelectorAll('tbody tr').length===4"));
  for(const width of [1280,375,320]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Desborde '+width);}
  await evaluar("document.querySelector('app-movimientos tbody summary').focus()");await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13,text:'\r'});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});assert(await evaluar("document.querySelector('app-movimientos tbody details').open"),'Detalle no accesible por teclado');
  error=403;await click('Actualizar');await esperar(()=>evaluar("document.querySelector('app-movimientos [role=alert]')?.textContent.includes('permiso')"));await click('Actualizar');await esperar(()=>evaluar("document.querySelectorAll('tbody tr').length===4"));
  base.perfil('LECTOR');await comando('Page.navigate',{url:'http://localhost:4200/app/reportes/movimientos'});await esperar(()=>evaluar("!!document.querySelector('#mov-cliente') && document.querySelector('.cuenta').textContent.includes('LECTOR')"));
  base.perfil('VENDEDOR');const antes=peticiones.filter(p=>p.path.includes('movimientos-guias')).length;await comando('Page.navigate',{url:'http://localhost:4200/app/reportes/movimientos'});await esperar(()=>evaluar("document.querySelector('app-movimientos')?.textContent.includes('No tienes permiso')"));assert(peticiones.filter(p=>p.path.includes('movimientos-guias')).length===antes,'Vendedor consultó historial');
  assert(peticiones.every(p=>p.metodo==='GET'),'Escritura inesperada');assert(!fallos.length,fallos.join('; '));console.log(JSON.stringify({resultado:'OK',movimientos:true,viewports:[1280,375,320],escrituras:0,transporte:'HTTP simulado sin backend/SQL'}));
 }
 return {responder,ejecutar};
}
