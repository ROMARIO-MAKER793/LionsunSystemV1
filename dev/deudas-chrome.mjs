// Respuestas fijas en memoria. Toda /api/ queda interceptada por el ensayo CDP existente.
import { simulacionRegistroCobranza } from './cobranzas-registro-chrome.mjs';
export function simulacionDeudas() {
  const base = simulacionRegistroCobranza(); base.perfil('ADMINISTRADOR');
  const peticiones = [], fallos = [];
  let siguienteError = 0, vacio = false;
  const codigos = ['DIAS_0_30','DIAS_31_60','DIAS_61_90','MAS_90'];
  const tramos = () => codigos.map(tramo => ({tramo,importePendiente:25,cantidadGuiasPendientes:1}));
  const cliente = id => ({clienteId:id,nombre:'Deudor simulado '+id,activo:id!==50,deudaPendienteTotal:100,cantidadGuiasPendientes:4,creditoDisponible:id===50?30:0,fechaEntregaPendienteMasAntigua:'2026-08-29',diasAntiguedadMaxima:91,tramos:tramos(),ultimoPagoReal:null});
  const fechas = {fechaConsulta:'2026-11-28',consultadoEn:'2026-11-29T04:30:00Z',zonaNegocio:'America/Lima'};
  const devolver = (v,status=200) => ({status,body:JSON.stringify(v)});
  function responder(r,u) {
    const path = u.pathname; peticiones.push({metodo:r.method,path,query:u.search});
    if(r.method==='GET' && path.startsWith('/api/admin/reportes/deudores')) {
      if(siguienteError) {const s=siguienteError;siguienteError=0;return devolver({},s);}
      const page=Number(u.searchParams.get('page')), id=u.searchParams.get('clienteId');
      if(u.searchParams.get('size')!=='20')fallos.push('Tamaño incorrecto');
      if(path==='/api/admin/reportes/deudores') {
        if(vacio)return devolver({...fechas,filtros:{clienteId:id?50:null},orden:u.searchParams.get('orden'),totales:{cantidadClientesDeudores:0,deudaPendienteTotal:0,cantidadGuiasPendientes:0,creditoDisponibleClientesDeudores:0,tramos:codigos.map(tramo=>({tramo,importePendiente:0,cantidadGuiasPendientes:0}))},clientes:{contenido:[],page,size:20,totalElementos:0,totalPaginas:0,hasNext:false}});
        if([...u.searchParams.keys()].some(k=>!['clienteId','orden','page','size'].includes(k)))fallos.push('Filtro inventado');
        const contenido=id?[cliente(50)]:page===0?Array.from({length:20},(_,i)=>cliente(50+i)):[cliente(70)];
        return devolver({...fechas,filtros:{clienteId:id?50:null},orden:u.searchParams.get('orden'),
          totales:{cantidadClientesDeudores:id?1:21,deudaPendienteTotal:id?100:2100,cantidadGuiasPendientes:id?4:84,creditoDisponibleClientesDeudores:30,
            tramos:codigos.map(tramo=>({tramo,importePendiente:id?25:525,cantidadGuiasPendientes:id?1:21}))},
          clientes:{contenido,page,size:20,totalElementos:id?1:21,totalPaginas:id?1:2,hasNext:!id&&page===0}});
      }
      if(path==='/api/admin/reportes/deudores/50/guias')return devolver({...fechas,resumenCliente:cliente(50),guias:{contenido:[
        {id:123,numeroGuia:'000032',fechaEntrega:'2026-08-29',cantidadDocenas:1,importeVigente:50,aplicadoNeto:25,saldoPendiente:25,diasAntiguedad:91,tramo:'MAS_90'},
        {id:122,numeroGuia:'000031',fechaEntrega:'2026-09-28',cantidadDocenas:1,importeVigente:25,aplicadoNeto:0,saldoPendiente:25,diasAntiguedad:61,tramo:'DIAS_61_90'},
        {id:121,numeroGuia:'000030',fechaEntrega:'2026-10-28',cantidadDocenas:1,importeVigente:25,aplicadoNeto:0,saldoPendiente:25,diasAntiguedad:31,tramo:'DIAS_31_60'},
        {id:120,numeroGuia:'000029',fechaEntrega:'2026-11-28',cantidadDocenas:1,importeVigente:25,aplicadoNeto:0,saldoPendiente:25,diasAntiguedad:0,tramo:'DIAS_0_30'},
      ],page,size:20,totalElementos:4,totalPaginas:1,hasNext:false}});
    }
    if(r.method==='GET'&&path==='/api/clientes')return devolver([{id:50,nombre:'Deudor simulado 50',documento:null,activo:false}]);
    if(path.startsWith('/api/auth/'))return base.responder(r,u);
    fallos.push('Consulta inesperada '+r.method+' '+path);return devolver({},405);
  }
  async function ejecutar({comando,evaluar,esperar,assert,capturar}) {
    const captura=async(etapa,selector)=>{if(capturar)await capturar({comando,evaluar,esperar,assert},etapa,selector);};
    await comando('Page.navigate',{url:'http://localhost:4200/app/reportes'});
    await esperar(()=>evaluar("document.querySelectorAll('app-deudas .resumen dd').length===4"));
    const click=t=>evaluar(`[...document.querySelectorAll('app-deudas button')].find(b=>b.textContent.trim()===${JSON.stringify(t)}).click()`);
    assert(await evaluar("!!document.querySelector('nav a[href=\"/app/reportes\"]')"),'Sin enlace Reportes');
    assert(await evaluar("document.querySelector('.resumen').textContent.includes('S/ 2,100.00') && document.querySelector('.resumen').textContent.includes('S/ 30.00')"),'Deuda y crédito incorrectos');
    assert(peticiones.filter(p=>p.path.startsWith('/api/admin/reportes/')).length===1,'Consultas iniciales duplicadas o N+1');
    assert(await evaluar("document.querySelectorAll('app-deudas .tramos > div').length===4 && document.querySelector('app-deudas time').textContent==='2026-11-28'"),'Tramos/fecha Lima');
    await captura('deudas-resumen');
    await captura('deudas-barras','app-barras-reporte');
    await click('Siguiente'); await esperar(()=>evaluar("document.querySelector('app-deudas tbody')?.textContent.includes('Deudor simulado 70')"));
    assert(await evaluar("document.querySelector('.resumen').textContent.includes('S/ 2,100.00')"),'Total cambió por página');
    await evaluar("{const s=document.querySelector('#reporte-orden');s.value='DEUDA';s.dispatchEvent(new Event('change'));}");
    await esperar(()=>evaluar("document.querySelectorAll('app-deudas tbody tr').length===20"));
    assert(peticiones.some(p=>p.query.includes('orden=DEUDA')&&p.query.includes('page=0')),'Orden/página incorrectos');
    await evaluar("{const e=document.querySelector('#reporte-cliente');e.value='Deudor';e.dispatchEvent(new Event('input'));document.querySelector('app-deudas form').requestSubmit();}");
    await esperar(()=>evaluar("!!document.querySelector('app-deudas .clientes button')"));
    await evaluar("document.querySelector('app-deudas .clientes button').focus()");
    await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13,text:'\r'});
    await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});
    await esperar(()=>evaluar("document.querySelector('app-deudas .resumen')?.textContent.includes('S/ 100.00')"));
    assert(peticiones.some(p=>p.query.includes('clienteId=50')),'Selección no envió ID');
    await click('Ver guías pendientes'); await esperar(()=>evaluar("document.querySelectorAll('app-deudas .detalle tbody tr').length===4"));
    assert(await evaluar("document.querySelector('a[href=\"/app/guias/120\"]').textContent==='000029'"),'Ceros/enlace incorrecto');
    await captura('deudas-guias','.detalle');
    for(const width of [1280,375,320]) {
      await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});
      assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Reporte desborda a '+width);
      assert(await evaluar("getComputedStyle(document.querySelector('app-deudas .tabla')).overflowX==='auto'"),'Tabla móvil sin desplazamiento');
      if(width===320) {
        await evaluar("document.querySelector('.menu').click()"); await esperar(()=>evaluar("document.querySelector('dialog').open"));
        assert(await evaluar("!!document.querySelector('dialog a[href=\"/app/reportes\"]')"),'Navegación móvil');
        await evaluar("document.querySelector('dialog .cerrar').click()"); await esperar(()=>evaluar("document.activeElement===document.querySelector('.menu')"));
      }
    }
    vacio=true;await click('Actualizar');await esperar(()=>evaluar("!!document.querySelector('app-barras-reporte .vacio')"));
    await captura('deudas-sin-pendientes','app-barras-reporte');vacio=false;
    siguienteError=503; await click('Actualizar'); await esperar(()=>evaluar("document.querySelector('app-deudas .error')?.textContent.includes('no está disponible')"));
    await click('Actualizar'); await esperar(()=>evaluar("!!document.querySelector('app-deudas .resumen')"));
    siguienteError=403; await click('Actualizar'); await esperar(()=>evaluar("document.querySelector('app-deudas .error')?.textContent.includes('permiso')"));
    base.perfil('LECTOR'); await comando('Page.navigate',{url:'http://localhost:4200/app/reportes'});
    await esperar(()=>evaluar("!!document.querySelector('app-deudas .resumen') && document.querySelector('.cuenta').textContent.includes('LECTOR')"));
    base.perfil('VENDEDOR'); const antes=peticiones.filter(p=>p.path.startsWith('/api/admin/reportes/')).length;
    await comando('Page.navigate',{url:'http://localhost:4200/app/reportes'}); await esperar(()=>evaluar("document.querySelector('app-deudas')?.textContent.includes('No tienes permiso')"));
    assert(peticiones.filter(p=>p.path.startsWith('/api/admin/reportes/')).length===antes,'VENDEDOR consultó reporte administrativo');
    assert(await evaluar("!document.querySelector('nav a[href=\"/app/reportes\"]')"),'Enlace visible para vendedor');
    base.perfil('LECTOR'); await comando('Page.navigate',{url:'http://localhost:4200/app/reportes'}); await esperar(()=>evaluar("!!document.querySelector('app-deudas .resumen')"));
    await evaluar("document.querySelector('.menu').click()"); await esperar(()=>evaluar("document.querySelector('dialog .salir')")); await evaluar("document.querySelector('dialog .salir').click()");
    await esperar(()=>evaluar("location.pathname==='/login' && !document.querySelector('app-deudas')"));
    assert(peticiones.every(p=>p.metodo==='GET'||p.path==='/api/auth/logout'),'Escritura comercial inesperada');
    assert(await evaluar('localStorage.length===0 && sessionStorage.length===0'),'Persistencia financiera inesperada'); assert(!fallos.length,fallos.join('; '));
    console.log(JSON.stringify({resultado:'OK',deudas:true,transporte:'HTTP simulado, sin backend ni SQL',viewports:[1280,375,320],escrituras_comerciales:0,comprobaciones:['totales globales y filtrados','cuatro tramos','fecha Lima','paginación','orden','selección teclado','guías explícitas sin N+1','crédito separado','roles','403/503 y reconsulta','menú móvil','logout']}));
  }
  return {responder,ejecutar};
}
