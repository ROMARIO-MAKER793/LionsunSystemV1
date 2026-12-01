// Ensayo de Ficha con datos ficticios y GET interceptados; nunca accede a SQL.
import { mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
import { simulacionClientesVisual } from './clientes-visual-chrome.mjs';
export function simulacionFichaVisual() {
  const base=simulacionClientesVisual(), peticiones=[], fallos=[];
  base.estadoCliente(1,true);
  let errorCuenta=false, vacio=false;
  const devolver=(v,status=200)=>({status,body:JSON.stringify(v)});
  const pag=(content,page=0,hasNext=false)=>({content,page,size:20,hasNext});
  const guias=Array.from({length:20},(_,i)=>({id:11+i,clienteId:1,numeroGuia:String(11+i).padStart(6,'0'),fechaEntrega:'2026-11-01',importeVigente:10,saldoPendiente:i<8?0:10,estado:'VIGENTE'}));
  const pago=(revertido=false)=>({cobranzaId:revertido?18:8,cliente:{id:1,nombre:'Empresa ficticia'},responsable:{id:1,nombre:'Responsable ficticio'},registradoEn:'2026-11-25T15:00:00Z',pago:{pagoId:revertido?19:9,codigoPago:revertido?'PAGO-FICTICIO-19':'PAGO-FICTICIO-9',monto:revertido?40:130,metodoPago:'YAPE',fechaPago:revertido?'2026-11-21':'2026-11-20',estado:revertido?'REVERTIDO':'VIGENTE',reversion:revertido?{reversionId:7,actorNombre:'Administrador ficticio',motivo:'Reversión ficticia de revisión',fechaEfectiva:'2026-11-24'}:null,aplicaciones:Array.from({length:revertido?4:8},(_,i)=>({aplicacionId:(revertido?100:200)+i,guiaId:11+i,numeroGuia:String(11+i).padStart(6,'0'),importeAplicado:10,importeNeto:revertido?0:10,fechaAplicacion:'2026-11-25',operacionId:22,origen:'INICIAL',tipoOperacion:'REGISTRAR_COBRANZA',compensaciones:revertido?[{compensacionId:300+i,fechaEfectiva:'2026-11-24',importe:10}]:[]}))}});
  function responder(r,u){
    peticiones.push({method:r.method,path:u.pathname,query:u.search});
    if(r.method!=='GET'){fallos.push('Intento de escritura');return devolver({},405);}
    if(u.pathname==='/api/admin/reportes/resumen')return devolver({ventasPorEntrega:{importeVigenteActual:12345.67,cantidadGuiasEntregadas:20},cobranzasPeriodo:{neto:3456.78},saldosActuales:{deudaTotal:120,clientesConDeuda:1},consultadoEn:'2026-12-01T15:00:00Z',zonaNegocio:'America/Lima'});
    if(u.pathname==='/api/admin/reportes/deudores')return devolver({totales:{tramos:[]},clientes:{contenido:[{clienteId:1,nombre:'Empresa ficticia de revisión',deudaPendienteTotal:120,ultimoPagoReal:null}]}});
    const m=u.pathname.match(/^\/api\/clientes\/1(\/.*)$/);
    if(!m)return base.responder(r,u);
    const page=Number(u.searchParams.get('page')??0), sufijo=m[1];
    if(sufijo==='/estado-cuenta'){
      if(errorCuenta){errorCuenta=false;return devolver({mensaje:'detalle-privado-simulado'},503);}
      return devolver({cliente:{id:1,nombre:'Empresa ficticia'},deudaPendienteTotal:vacio?0:120,creditoDisponible:vacio?0:50,cantidadGuiasPendientes:vacio?0:12,importeVigenteTotal:vacio?0:200,totalAplicado:vacio?0:80,ultimoPago:vacio?null:{pagoId:9,codigoPago:'PAGO-FICTICIO-9',cobranzaId:8,monto:130,metodoPago:'YAPE',fechaPago:'2026-11-20',operacionId:22,registradoEn:'2026-11-25T15:00:00Z'}});
    }
    if(sufijo==='/guias')return devolver(vacio?pag([],page):page===0?pag(guias,0,true):pag([{id:31,clienteId:1,numeroGuia:'000031',fechaEntrega:'2026-11-01',importeVigente:0,saldoPendiente:0,estado:'ANULADA'}],page));
    if(sufijo==='/cobranzas')return devolver(pag(vacio?[]:[pago(),pago(true)],page));
    if(sufijo==='/credito')return devolver({...pag(vacio?[]:[{pagoId:9,codigoPago:'PAGO-FICTICIO-9',cobranzaId:8,fechaPago:'2026-11-20',montoOriginal:130,aplicadoNeto:80,disponible:50}],page),clienteId:1,creditoDisponibleTotal:vacio?0:50});
    if(sufijo==='/credito/movimientos')return devolver({...pag(vacio?[]:[{tipo:'INGRESO_PAGO',referenciaId:9,pagoId:9,codigoPago:'PAGO-FICTICIO-9',cobranzaId:8,guiaId:null,aplicacionId:null,operacionId:22,tipoOperacion:'REGISTRAR_COBRANZA',fechaEfectiva:'2026-11-20',registradoEn:'2026-11-25T15:00:00Z',importe:130}],page),clienteId:1});
    fallos.push('API de ficha inesperada: '+sufijo);return devolver({},404);
  }
  async function ejecutar({comando,evaluar,esperar,assert}){
    const carpeta=resolve('.local/ficha-visual-'+Date.now());await mkdir(carpeta,{recursive:true});
    const medirTarjetas=(selector,icono)=>evaluar(`(() => [...document.querySelectorAll(${JSON.stringify(selector)})].map(a=>{const b=a.querySelector(${JSON.stringify(icono)}),svg=b?.querySelector('svg'),s=getComputedStyle(a),v=a.querySelector('strong'),r=svg?.getBoundingClientRect();return {titulo:a.querySelector('h2,.rotulo')?.textContent,svg:!!svg&&r.width>0&&r.height>0&&getComputedStyle(svg).visibility==='visible'&&Number(getComputedStyle(svg).opacity)>0,color:getComputedStyle(b).color,fondoIcono:getComputedStyle(b).backgroundColor,tamanoIcono:getComputedStyle(b).width,fondo:s.backgroundImage,radio:s.borderRadius,sombra:s.boxShadow,fuenteValor:getComputedStyle(v).fontSize,pesoValor:getComputedStyle(v).fontWeight};}))()`);
    await comando('Page.navigate',{url:'http://localhost:4200/app'});
    await esperar(()=>evaluar("document.querySelectorAll('app-inicio .tarjetas article').length===4"));
    const referenciaInicio=await medirTarjetas('app-inicio .tarjetas article','.icono-kpi');
    const medirZona=selector=>evaluar(`(() => {const s=getComputedStyle(document.querySelector(${JSON.stringify(selector)}));return Object.fromEntries(['display','alignItems','minHeight','padding','color','backgroundColor','border','borderRadius','fontSize','whiteSpace'].map(k=>[k,s[k]]));})()`);
    const referenciaZona=await medirZona('app-inicio .zona');
    assert(referenciaInicio.length===4&&referenciaInicio.every(c=>c.svg),'Inicio debe aportar cuatro SVG reales como referencia');
    for(const width of [1280,375]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<=760});await evaluar('window.scrollTo(0,0)');const shot=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});await writeFile(join(carpeta,'referencia-inicio-'+width+'.png'),Buffer.from(shot.data,'base64'));}
    await comando('Emulation.setDeviceMetricsOverride',{width:1280,height:900,deviceScaleFactor:1,mobile:false});
    const lista=()=>esperar(()=>evaluar("document.querySelectorAll('app-clientes tbody tr').length===20"));
    const listaFicha=()=>esperar(()=>evaluar("document.querySelectorAll('app-ficha-cliente .resumen article').length===4&&!!document.querySelector('app-ficha-cliente .identidad h1')&&![...document.querySelectorAll('app-ficha-cliente [role=status]')].some(e=>e.textContent.trim().startsWith('Cargando '))"));
    const negocio=()=>peticiones.filter(p=>/^\/api\/clientes\/1(?:\/|$)/.test(p.path)).length;
    const recargarFicha=async()=>{const antes=negocio();await comando('Page.reload');await esperar(()=>negocio()>=antes+3);await listaFicha();};
    const tab=async id=>{await evaluar(`document.querySelector('#tab-${id}').click()`);await esperar(()=>evaluar(`document.querySelector('#tab-${id}').getAttribute('aria-selected')==='true'&&![...document.querySelectorAll('#panel-ficha [role=status]')].some(e=>e.textContent.trim().startsWith('Cargando '))`));};
    await comando('Page.navigate',{url:'http://localhost:4200/app/clientes'});await lista();
    assert(JSON.stringify(await medirZona('.contexto-comercial'))===JSON.stringify(referenciaZona),'Etiqueta de Clientes no coincide con Inicio');
    await evaluar("document.querySelector('app-clientes tbody a').click()");await listaFicha();
    assert(negocio()===3,'La entrada debe mantener tres GET');
    assert(await evaluar("document.querySelectorAll('main h1').length===1&&!document.body.textContent.includes('ESPACIO DE TRABAJO')&&!document.body.textContent.includes('Gestión de ventas y cobranzas')&&!document.querySelector('.contexto-moneda')&&document.querySelectorAll('.contexto-comercial').length===1"),'Cabecera duplicada o contexto perdido');
    assert(JSON.stringify(await medirZona('.contexto-comercial'))===JSON.stringify(referenciaZona),'Etiqueta de Ficha no coincide con Inicio');
    const comparacionFicha=await medirTarjetas('app-ficha-cliente .resumen article','.icono-resumen');
    assert(comparacionFicha.length===4&&comparacionFicha.every(c=>c.svg),'Deben existir cuatro SVG financieros visibles');
    for(let i=0;i<4;i++)for(const propiedad of ['color','fondoIcono','tamanoIcono','fondo','radio','sombra','fuenteValor','pesoValor'])assert(comparacionFicha[i][propiedad]===referenciaInicio[i][propiedad],`Ficha no coincide con Inicio en tarjeta ${i+1}: ${propiedad}`);
    assert(await evaluar("document.querySelector('main h1').textContent===document.querySelector('.identidad h1').textContent&&document.querySelector('main h1').textContent.includes('Empresa ficticia')"),'El nombre real recibido debe ser el título');
    assert(await evaluar("[...document.querySelectorAll('.resumen article strong')].map(e=>e.textContent.replace(/[^0-9.-]/g,'')).join('|')==='120.00|50.00|12|130.00'"),'Se alteraron KPI o se compensó deuda con crédito');
    assert(await evaluar("document.querySelector('.resumen article:last-child').textContent.includes('20/11/2026')"),'Último pago vigente confundido con revertido');
    for(const width of [1280,1024,768,375,320]){
      await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<=760});await evaluar('window.scrollTo(0,0)');
      assert(await evaluar("document.documentElement.scrollWidth<=innerWidth+1&&document.querySelectorAll('[role=tab]').length===4&&[...document.querySelectorAll('[role=tab]')].every(b=>b.getBoundingClientRect().height>=44)"),'Ficha desborda o pestañas pequeñas a '+width);
      assert(await evaluar("!document.body.textContent.includes('ESPACIO DE TRABAJO')&&!document.body.textContent.includes('Gestión de ventas y cobranzas')&&document.querySelectorAll('.icono-resumen svg').length===4&&!!document.querySelector('.actualizar')&&!!document.querySelector('.volver')&&!!document.querySelector('.acciones-cliente a[href$=\"/editar\"]')&&!!document.querySelector('.accion-estado')"),'Textos redundantes o acciones perdidas a '+width);
      const cabecera=await evaluar(`(() => {const z=document.querySelector('.contexto-comercial'),b=document.querySelector('app-ficha-cliente .actualizar'),zr=z.getBoundingClientRect(),br=b.getBoundingClientRect();return {texto:z.textContent,visible:zr.width>0&&zr.height>0,mismaFila:Math.abs((zr.top+zr.bottom)/2-(br.top+br.bottom)/2)<2,orden:zr.right<=br.left,barra:getComputedStyle(document.querySelector('.barra-movil')).display,duplicada:document.querySelectorAll('.contexto-comercial,.contexto-moneda').length!==1};})()`);
      assert(cabecera.texto==='PEN · America/Lima'&&cabecera.visible&&!cabecera.duplicada,'Etiqueta ausente o duplicada a '+width);
      assert(width<=760||cabecera.barra==='none','Franja superior redundante a '+width);
      assert(width<768||(cabecera.mismaFila&&cabecera.orden),'Etiqueta no alineada junto a Actualizar ficha a '+width);
      if([1280,375,320].includes(width)){
        const shot=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});await writeFile(join(carpeta,'ficha-'+width+'.png'),Buffer.from(shot.data,'base64'));
        const clip=await evaluar("(() => {const r=document.querySelector('app-ficha-cliente .resumen').getBoundingClientRect();return {x:r.left+scrollX,y:r.top+scrollY,width:r.width,height:r.height,scale:1};})()");
        const tarjetas=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:true,clip});await writeFile(join(carpeta,'tarjetas-ficha-'+width+'.png'),Buffer.from(tarjetas.data,'base64'));
      }
    }
    const antesActualizar=negocio();await evaluar("document.querySelector('app-ficha-cliente .actualizar').click()");await listaFicha();assert(negocio()===antesActualizar+3,'Actualizar consultó pestañas todavía no visitadas');
    await evaluar("document.querySelector('.paginacion button:last-child').click()");await esperar(()=>evaluar("document.querySelector('#panel-ficha').textContent.includes('000031')"));
    assert(new URLSearchParams(peticiones.filter(p=>p.path.endsWith('/guias')).at(-1).query).get('page')==='1','Paginación no real');
    await evaluar("document.querySelector('.paginacion button:first-child').click()");await esperar(()=>evaluar("document.querySelectorAll('#panel-ficha tbody tr').length===20"));
    assert(await evaluar("document.querySelector('#panel-ficha .tabla a').getAttribute('href')==='/app/guias/11'"),'Ruta de guía alterada');
    await tab('pagos');assert(await evaluar("document.querySelectorAll('.pago').length===2&&document.querySelector('.reversion').textContent.includes('Reversión ficticia')&&document.querySelector('.pago details').textContent.includes('10.00')"),'Pagos o aplicaciones perdidos');
    await tab('credito');assert(await evaluar("document.querySelector('#panel-ficha').textContent.includes('50.00')&&document.querySelectorAll('#panel-ficha table').length===2&&document.querySelector('#panel-ficha').textContent.includes('no se aplica automáticamente')"),'Crédito incompleto');
    await tab('datos');assert(await evaluar("!!document.querySelector('dl.datos')&&document.querySelector('dl.datos').textContent.includes('00000000001')"),'Datos no disponibles');
    const antesTodas=negocio();await evaluar("document.querySelector('app-ficha-cliente .actualizar').click()");await listaFicha();assert(negocio()===antesTodas+6,'Actualizar no renovó las seis secciones visitadas');
    await tab('guias');await evaluar("document.querySelector('#tab-guias').focus()");
    await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'ArrowRight',code:'ArrowRight',windowsVirtualKeyCode:39});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'ArrowRight',code:'ArrowRight',windowsVirtualKeyCode:39});
    await esperar(()=>evaluar("document.querySelector('#tab-pagos').getAttribute('aria-selected')==='true'&&document.activeElement===document.querySelector('#tab-pagos')"));
    errorCuenta=true;await evaluar("document.querySelector('app-ficha-cliente .actualizar').click()");await esperar(()=>evaluar("!!document.querySelector('app-ficha-cliente [role=alert]')&&!document.querySelector('.resumen')"));
    assert(await evaluar("!document.body.textContent.includes('detalle-privado-simulado')"),'Error expone datos privados');
    await evaluar("document.querySelector('app-ficha-cliente [role=alert] button').click()");await listaFicha();
    vacio=true;await evaluar("document.querySelector('app-ficha-cliente .actualizar').click()");await listaFicha();assert(await evaluar("document.querySelector('.sin-pago').textContent==='Sin pagos vigentes'"),'Ausencia de último pago incorrecta');
    await tab('guias');assert(await evaluar("document.querySelector('#panel-ficha').textContent.includes('No hay guías')"),'Vacío de guías incorrecto');
    vacio=false;
    for(const activo of [false,true]){
      base.estadoCliente(1,activo);await recargarFicha();
      assert(await evaluar(`document.querySelector('.documento-estado app-estado-cliente').textContent.trim()==='${activo?'Activo':'Inactivo'}'&&document.querySelector('a.accion-estado').textContent.trim()==='${activo?'Desactivar cliente':'Reactivar cliente'}'`),'Estado real no reflejado');
      await evaluar("document.querySelector('a.accion-estado').click()");await esperar(()=>evaluar("!!document.querySelector('app-cliente-formulario input[type=checkbox]')"));
      assert(await evaluar("!document.querySelector('app-cliente-formulario input[type=checkbox]').checked"),'Confirmación de estado preaceptada');
      await evaluar("[...document.querySelectorAll('app-cliente-formulario button')].find(b=>b.textContent.trim()==='Cancelar').click()");await listaFicha();
      assert(await evaluar("location.pathname==='/app/clientes/1'"),'Cancelar el estado debe regresar a la ficha');
    }
    for(const rol of ['LECTOR','VENDEDOR']){base.perfil(rol);await recargarFicha();
      assert(await evaluar(`!document.querySelector('a.accion-estado')&&!!document.querySelector('a[href="/app/clientes/1/editar"]')===${rol==='VENDEDOR'}`),'Acciones no autorizadas para '+rol);
    }
    await evaluar("document.querySelector('app-ficha-cliente .volver').click()");await lista();
    assert(peticiones.every(p=>p.method==='GET')&&fallos.length===0,fallos.join('; ')||'El ensayo intentó escrituras');
    const resultado={resultado:'OK',transporte:'API ficticia interceptada, sin SQL ni escrituras',viewports:[1280,1024,768,375,320],carpeta,referenciaInicio,comparacionFicha,referenciaZona,comprobaciones:['etiquetas junto a acciones sin duplicación','estilo de etiqueta idéntico a Inicio','franja redundante retirada en desktop','cuatro KPI y cuatro SVG','comparación con Inicio en localhost','textos decorativos ausentes en desktop/móvil','último pago vigente','pestañas','teclado','actualizar 3/6 GET','paginación','guía por ID','pagos/reversión','crédito sin compensación','datos','vacío/error','activo/inactivo','confirmación sin aceptar','roles','regreso al listado']};
    await writeFile(join(carpeta,'resultado.json'),JSON.stringify(resultado,null,2));console.log(JSON.stringify(resultado,null,2));
  }
  return {responder,ejecutar};
}
