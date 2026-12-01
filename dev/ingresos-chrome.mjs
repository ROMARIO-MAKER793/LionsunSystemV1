// Escenarios contractuales fijos. Solo HTTP interceptado; no conexión al backend o SQL.
import { simulacionRegistroCobranza } from './cobranzas-registro-chrome.mjs';
import { simulacionDeudas } from './deudas-chrome.mjs';
export function simulacionIngresos() {
  const base=simulacionRegistroCobranza(),deudas=simulacionDeudas();base.perfil('ADMINISTRADOR');
  const peticiones=[],fallos=[];let siguienteError=0;
  const persona={id:7,nombre:'Cobrador original'},otro={id:8,nombre:'Otro cobrador'},actor={id:9,nombre:'Administrador reversor'};
  const cliente={id:50,nombre:'Cliente ingresos simulado',documento:null,activo:false};
  const t=(bruto,reversiones,neto,cantidadIngresos,cantidadReversiones)=>({bruto,reversiones,neto,cantidadIngresos,cantidadReversiones});
  const cero=t(0,0,0,0,0);
  const pago=(id,metodoPago,monto,cobrador=persona)=>({tipo:'INGRESO_PAGO',referenciaId:id,pagoId:id,codigoPago:'PAGO-FIXTURE-'+id,cobranzaId:id,fechaEfectiva:'2026-11-28',fechaPagoOriginal:'2026-11-28',metodoPago,cliente:{id:cliente.id,nombre:cliente.nombre},cobrador,actor:cobrador,operacionId:id,registradoEn:'2026-11-29T04:30:00Z',montoOriginal:monto,importeNeto:monto,estadoPagoActual:'VIGENTE',referenciaExterna:null});
  const original={...pago(91,'EFECTIVO',60),fechaEfectiva:'2026-11-27',fechaPagoOriginal:'2026-11-27',estadoPagoActual:'REVERTIDO'};
  const reverso={...original,tipo:'REVERSION_PAGO',referenciaId:92,fechaEfectiva:'2026-11-28',actor,operacionId:94,importeNeto:-60};
  const eventos=[reverso,pago(93,'YAPE',80),pago(95,'PLIN',40,otro),pago(96,'TRANSFERENCIA_BCP',20,otro),...Array.from({length:20},(_,i)=>pago(100+i,'EFECTIVO',1,otro)),original];
  const devolver=(v,status=200)=>({status,body:JSON.stringify(v)});
  function responder(r,u) {
    const path=u.pathname;peticiones.push({metodo:r.method,path,query:u.search});
    if(r.method==='GET'&&path.startsWith('/api/admin/reportes/cobranzas')) {
      if(path.endsWith('/exportacion')) {
        const csv='\uFEFFFecha efectiva;Tipo;Cliente ID;Cliente;Método;Cobrador ID;Cobrador;Pago ID;Código pago;Cobranza ID;Importe original PEN;Efecto PEN;Estado actual;Fecha pago original;Operación ID;Actor ID;Actor;Registro UTC;Referencia\r\n';
        return {status:200,body:csv,headers:[{name:'Content-Type',value:'text/csv;charset=UTF-8'},{name:'Content-Disposition',value:'attachment; filename="cobranzas.csv"'},{name:'X-Export-Rows',value:'0'}]};
      }
      if(siguienteError){const status=siguienteError;siguienteError=0;return devolver({},status);}
      const desde=u.searchParams.get('desde'),hasta=u.searchParams.get('hasta'),metodo=u.searchParams.get('metodoPago'),cobrador=u.searchParams.get('cobradorId'),id=u.searchParams.get('clienteId'),agruparPor=u.searchParams.get('agruparPor'),page=Number(u.searchParams.get('page'));
      if([...u.searchParams.keys()].some(k=>!['desde','hasta','metodoPago','clienteId','cobradorId','agruparPor','page','size'].includes(k)))fallos.push('Filtro inventado');
      if(u.searchParams.get('size')!=='20')fallos.push('Tamaño incorrecto');
      const vacio=hasta<'2026-11-27'||desde>'2026-11-28';
      // Totales esperados fijos del escenario, independientes del contenido de cada página.
      const porMetodo={EFECTIVO:t(80,60,20,21,1),YAPE:t(80,0,80,1,0),PLIN:t(40,0,40,1,0),TRANSFERENCIA_BCP:t(20,0,20,1,0)};
      const totales=vacio?cero:metodo?porMetodo[metodo]:cobrador==='7'?t(140,60,80,2,1):desde==='2026-11-28'?t(160,60,100,23,1):hasta==='2026-11-27'?t(60,0,60,1,0):t(220,60,160,24,1);
      const comunes={periodo:{desde,hasta},filtros:{clienteId:id?50:null,metodoPago:metodo,cobradorId:cobrador?7:null},totales,consultadoEn:'2026-11-29T04:30:00Z',zonaNegocio:'America/Lima'};
      const paginar=contenido=>({contenido:contenido.slice(page*20,page*20+20),page,size:20,totalElementos:contenido.length,totalPaginas:contenido.length>20?2:contenido.length?1:0,hasNext:page===0&&contenido.length>20});
      if(path==='/api/admin/reportes/cobranzas')return devolver({...comunes,movimientos:paginar(eventos.filter(e=>e.fechaEfectiva>=desde&&e.fechaEfectiva<=hasta&&(!metodo||e.metodoPago===metodo)&&(!cobrador||e.cobrador.id===7)))});
      const grupos=vacio?[]:agruparPor==='METODO'?Object.entries(porMetodo).filter(([m])=>!metodo||m===metodo).map(([metodoPago,totales])=>({metodoPago,cobrador:null,totales})):
        [{metodoPago:null,cobrador:persona,totales:t(140,60,80,2,1)},...cobrador?[]:[{metodoPago:null,cobrador:otro,totales:t(80,0,80,22,0)}]];
      return devolver({...comunes,agruparPor,grupos:paginar(grupos)});
    }
    if(r.method==='GET'&&path.startsWith('/api/admin/reportes/deudores'))return deudas.responder(r,u);
    if(r.method==='GET'&&path==='/api/clientes')return devolver([cliente]);
    if(path.startsWith('/api/auth/'))return base.responder(r,u);
    fallos.push('Solicitud inesperada '+r.method+' '+path);return devolver({},405);
  }
  async function ejecutar({comando,evaluar,esperar,assert,capturar}) {
    const captura=async(etapa,selector)=>{if(capturar)await capturar({comando,evaluar,esperar,assert},etapa,selector);};
    await comando('Page.navigate',{url:'http://localhost:4200/app/reportes'});
    await esperar(()=>evaluar("!!document.querySelector('app-reportes-nav a[href=\"/app/reportes/ingresos\"]')"));
    await evaluar("document.querySelector('app-reportes-nav a[href=\"/app/reportes/ingresos\"]').click()");
    await esperar(()=>evaluar("document.querySelectorAll('app-ingresos .resumen dd').length===5"));
    const click=t=>evaluar(`[...document.querySelectorAll('app-ingresos button')].find(b=>b.textContent.trim()===${JSON.stringify(t)}).click()`);
    const input=(id,value)=>evaluar(`{const e=document.getElementById(${JSON.stringify(id)});e.value=${JSON.stringify(value)};e.dispatchEvent(new Event('input'));}`);
    const rango=async(desde,hasta)=>{await input('ingresos-desde',desde);await input('ingresos-hasta',hasta);await click('Consultar');};
    await rango('2026-11-01','2026-11-30');await esperar(()=>evaluar("document.querySelector('.resumen')?.textContent.includes('S/ 160.00')"));
    await captura('ingresos-periodo');
    await captura('ingresos-indicadores','.resumen');
    assert(await evaluar("!document.querySelector('app-ingresos app-barras-reporte')&&document.querySelector('.evolucion-pendiente').textContent.includes('no disponible')"),'Se inventó una serie temporal');
    if(process.argv.includes('--csv')) {
      await evaluar("window.csvCapturados=[];URL.createObjectURL=b=>{window.csvCapturados.push(b);return 'blob:simulado'};URL.revokeObjectURL=()=>{};HTMLAnchorElement.prototype.click=function(){if(!this.download)throw Error('Enlace inesperado')}");
      for(const width of [1280,375,320]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'CSV desborda');}
      await click('Exportar CSV');await esperar(()=>evaluar('window.csvCapturados.length===1'));
      assert(await evaluar("window.csvCapturados[0].arrayBuffer().then(b=>new Uint8Array(b)[0]===239)"),'CSV sin BOM');
      console.log(JSON.stringify({resultado:'OK',csv:true,descargas_simuladas:1,viewports:[1280,375,320]}));
    }
    assert(await evaluar("document.querySelectorAll('app-ingresos tbody tr').length===20"),'Primera página incorrecta');
    await click('Siguiente');await esperar(()=>evaluar("document.querySelectorAll('app-ingresos tbody tr').length===5"));
    assert(await evaluar("document.querySelector('.resumen').textContent.includes('S/ 220.00') && document.querySelector('.resumen').textContent.includes('S/ 160.00')"),'Se sumó una página');
    assert(await evaluar("document.querySelector('app-ingresos tbody').textContent.includes('Ingreso original') && document.querySelector('app-ingresos tbody').textContent.includes('Revertido')"),'Original revertido desapareció');
    await rango('2026-11-28','2026-11-28');await esperar(()=>evaluar("document.querySelector('.resumen')?.textContent.includes('S/ 100.00')"));
    assert(await evaluar("document.querySelector('app-ingresos tbody').textContent.includes('S/ -60.00') && document.querySelector('app-ingresos tbody').textContent.includes('2026-11-27')"),'Reversión/fecha original');
    await rango('2026-11-27','2026-11-27');await esperar(()=>evaluar("document.querySelectorAll('app-ingresos tbody tr').length===1"));
    assert(await evaluar("document.querySelector('.resumen').textContent.includes('S/ 60.00') && document.querySelector('.resumen').textContent.includes('S/ 0.00')"),'Reversión descontada del período incorrecto');
    const antes=peticiones.length;await rango('2026-12-01','2026-11-01');await esperar(()=>evaluar("document.querySelector('app-ingresos .error')?.textContent.includes('fechas válidas')"));assert(peticiones.length===antes,'Rango inválido enviado');
    await rango('2026-11-01','2026-11-30');await esperar(()=>evaluar("!!document.querySelector('.resumen')"));
    await click('Por método');await esperar(()=>evaluar("document.querySelector('app-ingresos > h3')?.textContent.includes('método')"));
    await captura('ingresos-metodos','app-ingresos > h3');
    assert(await evaluar("document.querySelector('app-ingresos tbody').textContent.includes('Transferencia BCP') && document.querySelectorAll('app-ingresos tbody tr').length===4"),'Métodos agrupados');
    await click('Por cobrador');await esperar(()=>evaluar("!!document.querySelector('app-ingresos button[aria-label=\"Filtrar por cobrador Cobrador original\"]')"));
    await evaluar("document.querySelector('app-ingresos button[aria-label=\"Filtrar por cobrador Cobrador original\"]').focus()");
    await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13,text:'\r'});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});
    await esperar(()=>evaluar("document.querySelector('app-ingresos .resumen')?.textContent.includes('S/ 140.00')"));assert(peticiones.some(p=>p.query.includes('cobradorId=7')),'ID cobrador equivocado');
    await click('Quitar cobrador');await esperar(()=>evaluar("document.querySelectorAll('app-ingresos tbody tr').length===2"));
    await click('Movimientos');await esperar(()=>evaluar("!!document.querySelector('.resumen')"));
    await evaluar("{const e=document.querySelector('#ingresos-metodo');e.value='YAPE';e.dispatchEvent(new Event('change'));}");await click('Consultar');await esperar(()=>evaluar("document.querySelector('.resumen')?.textContent.includes('S/ 80.00')"));
    assert(await evaluar("document.querySelectorAll('app-ingresos tbody tr').length===1"),'Filtro método');
    await evaluar("document.querySelector('.busqueda-cliente').open=true");await input('ingresos-cliente','Cliente');await click('Buscar cliente');await esperar(()=>evaluar("!!document.querySelector('app-ingresos .clientes button')"));await evaluar("document.querySelector('app-ingresos .clientes button').click()");
    await esperar(()=>evaluar("!!document.querySelector('app-ingresos .resumen')"));assert(peticiones.some(p=>p.query.includes('clienteId=50')),'Cliente no seleccionado por ID');
    for(const width of [1280,375,320]){await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Reporte desborda '+width);}
    await evaluar("document.querySelector('.menu').click()");await esperar(()=>evaluar("document.querySelector('dialog').open"));assert(await evaluar("!!document.querySelector('dialog a[href=\"/app/reportes\"]')"),'Reportes móvil');await evaluar("document.querySelector('dialog .cerrar').click()");await esperar(()=>evaluar("document.activeElement===document.querySelector('.menu')"));
    siguienteError=503;await click('Actualizar');await esperar(()=>evaluar("document.querySelector('app-ingresos .error')?.textContent.includes('no está disponible')"));await click('Actualizar');await esperar(()=>evaluar("!!document.querySelector('.resumen')"));
    siguienteError=403;await click('Actualizar');await esperar(()=>evaluar("document.querySelector('app-ingresos .error')?.textContent.includes('permiso')"));
    await rango('2099-01-01','2099-01-02');await esperar(()=>evaluar("document.querySelector('app-ingresos tbody')?.textContent.includes('Sin movimientos')"));
    await captura('ingresos-sin-movimientos','.resumen');
    base.perfil('LECTOR');await comando('Page.navigate',{url:'http://localhost:4200/app/reportes/ingresos'});await esperar(()=>evaluar("!!document.querySelector('app-ingresos .resumen') && document.querySelector('.cuenta').textContent.includes('LECTOR')"));
    base.perfil('VENDEDOR');const reportes=()=>peticiones.filter(p=>p.path.startsWith('/api/admin/reportes')).length;const consultas=reportes();await comando('Page.navigate',{url:'http://localhost:4200/app/reportes/ingresos'});await esperar(()=>evaluar("document.querySelector('app-ingresos')?.textContent.includes('No tienes permiso')"));assert(reportes()===consultas,'VENDEDOR consultó reporte');
    base.perfil('LECTOR');await comando('Page.navigate',{url:'http://localhost:4200/app/reportes/ingresos'});await esperar(()=>evaluar("!!document.querySelector('app-ingresos .resumen')"));await evaluar("document.querySelector('.menu').click()");await esperar(()=>evaluar("!!document.querySelector('dialog .salir')"));await evaluar("document.querySelector('dialog .salir').click()");await esperar(()=>evaluar("location.pathname==='/login' && !document.querySelector('app-ingresos')"));
    assert(peticiones.every(p=>p.metodo==='GET'||p.path==='/api/auth/logout'),'Escritura comercial inesperada');assert(await evaluar('localStorage.length===0&&sessionStorage.length===0'),'Datos persistentes inesperados');assert(!fallos.length,fallos.join('; '));
    console.log(JSON.stringify({resultado:'OK',ingresos:true,transporte:'HTTP simulado sin backend/SQL',viewports:[1280,375,320],escrituras_comerciales:0,comprobaciones:['navegación Deudas/Ingresos','períodos','paginación sin sumar filas','ingreso original revertido','reversión en fecha distinta','métodos','cobrador distinto de actor','filtros','teclado','403/503','vacío','roles','logout']}));
  }
  return {responder,ejecutar};
}
