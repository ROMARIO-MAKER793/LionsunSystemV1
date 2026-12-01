// Datos exclusivamente ficticios, usados por --visual-clientes. Toda /api/ queda interceptada.
import { mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
export function simulacionClientesVisual() {
  const filas = Array.from({ length: 27 }, (_, i) => ({ id: i + 1,
    nombre: i === 0 ? 'Empresa ficticia con razón social extensa para comprobar identificación completa sin truncamiento' : `Empresa ficticia ${String(i + 1).padStart(2,'0')}`,
    documento: i === 4 ? null : String(i + 1).padStart(11,'0'), activo: i % 3 !== 0,
  }));
  const peticiones = [], fallos = [];
  let rol = 'ADMINISTRADOR', errorSiguiente = 0, demoraSiguiente = 0;
  const respuesta = (data, status = 200, demoraMs = 0) => ({ status, body: JSON.stringify(data), demoraMs });
  function responder(request, url) {
    peticiones.push({ method: request.method, path: url.pathname, query: url.search });
    if (request.method !== 'GET') { fallos.push('Intento de escritura'); return respuesta({},405); }
    if (url.pathname === '/api/auth/me') return rol === 'ANONIMO' ? respuesta({},401) : respuesta({ id: 1, nombre: 'Persona ficticia de revisión', username: 'visual-ficticio', rol, activo: true });
    if (url.pathname === '/api/auth/csrf') return respuesta({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'csrf-ficticio-no-utilizable' });
    if (url.pathname === '/api/clientes') {
      if ([...url.searchParams.keys()].some(k=>!['nombre','dni','page','size'].includes(k))) fallos.push('Filtro nuevo o indebido');
      if (errorSiguiente) { const status=errorSiguiente;errorSiguiente=0;return respuesta({ mensaje: 'detalle-privado-simulado' },status); }
      const nombre=(url.searchParams.get('nombre')??'').toLowerCase(), dni=url.searchParams.get('dni');
      const page=Number(url.searchParams.get('page')), size=Number(url.searchParams.get('size'));
      const filtradas=filas.filter(c=>c.nombre.toLowerCase().includes(nombre)&&(!dni||c.documento===dni));
      const demora=demoraSiguiente;demoraSiguiente=0;
      return respuesta(filtradas.slice(page*size,(page+1)*size),200,demora);
    }
    const ficha=url.pathname.match(/^\/api\/clientes\/(\d+)(\/.*)?$/);
    if (ficha) {
      const c=filas.find(c=>c.id===Number(ficha[1])); if(!c)return respuesta({},404);
      if(!ficha[2]) return respuesta({...c,telefono:null,direccion:null,version:0,creadoEn:'2026-12-01T15:00:00Z',actualizadoEn:null});
      if(ficha[2]==='/estado-cuenta') return respuesta({cliente:{...c},deudaPendienteTotal:0,creditoDisponible:0,cantidadGuiasPendientes:0,importeVigenteTotal:0,totalAplicado:0,ultimoPago:null});
      if(ficha[2]==='/guias') return respuesta({content:[],page:0,size:20,hasNext:false});
    }
    fallos.push('API inesperada: '+url.pathname);return respuesta({},404);
  }
  async function ejecutar({comando,evaluar,esperar,assert}) {
    const carpeta=resolve('.local/clientes-visual-'+Date.now());await mkdir(carpeta,{recursive:true});
    const listar=()=>esperar(()=>evaluar("document.querySelectorAll('app-clientes tbody tr').length===20"));
    const contar=()=>peticiones.filter(p=>p.path==='/api/clientes').length;
    const ultima=()=>new URLSearchParams(peticiones.filter(p=>p.path==='/api/clientes').at(-1).query);
    const buscar=async(nombre='',documento='')=>{
      const antes=contar();
      await evaluar(`(() => {for(const [name,value] of ${JSON.stringify([['nombre',nombre],['documento',documento]])}){const e=document.querySelector('app-clientes input[name='+name+']');e.value=value;e.dispatchEvent(new Event('input',{bubbles:true}));}document.querySelector('app-clientes form').requestSubmit();})()`);
      await esperar(()=>contar()>antes);
      await esperar(()=>evaluar("!document.querySelector('app-clientes [aria-busy=true]')"));
    };
    await comando('Page.navigate',{url:'http://localhost:4200/app/clientes'});await listar();
    assert(await evaluar("document.querySelectorAll('main h1').length===1 && document.querySelector('main h1').textContent==='Clientes' && !document.querySelector('main .cabecera') && !document.querySelector('.rotulo-nav') && !document.querySelector('.contexto-escritorio') && !document.querySelector('.contexto-moneda') && document.querySelectorAll('.contexto-comercial').length===1 && document.querySelector('main').textContent.includes('Consulta y administra tus clientes')"),'Cabecera o contexto incorrectos');
    const viewports=[];
    for(const width of [1280,1024,768,375,320]){
      await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<=760});
      await evaluar('window.scrollTo(0,0)');
      const estado=await evaluar(`(() => {const app=document.querySelector('app-clientes'),a=app.querySelector('.nuevo-cliente'),h=app.querySelector('h1'),f=app.querySelector('footer.paginacion');return {width:innerWidth,overflow:document.documentElement.scrollWidth>innerWidth+1,tableOverflow:app.querySelector('.tabla').scrollWidth>app.querySelector('.tabla').clientWidth+1,footer:!!f&&!!f.closest('.listado'),states:app.textContent.includes('Activo')&&app.textContent.includes('Inactivo'),noAmounts:!app.textContent.includes('S/'),longName:app.querySelector('tbody a').textContent,primary:getComputedStyle(a).backgroundColor,aligned:innerWidth<1100||a.getBoundingClientRect().left>h.getBoundingClientRect().right};})()`);
      assert(!estado.overflow&&!estado.tableOverflow&&estado.footer&&estado.states&&estado.noAmounts&&estado.aligned,'Distribución incorrecta: '+JSON.stringify(estado));
      assert(estado.longName===filas[0].nombre,'Nombre truncado');viewports.push(estado);
      const cabecera=await evaluar(`(() => {const z=document.querySelector('.contexto-comercial'),b=document.querySelector('.nuevo-cliente'),zr=z.getBoundingClientRect(),br=b.getBoundingClientRect();return {texto:z.textContent,visible:zr.width>0&&zr.height>0,mismaFila:Math.abs((zr.top+zr.bottom)/2-(br.top+br.bottom)/2)<2,orden:zr.right<=br.left,barra:getComputedStyle(document.querySelector('.barra-movil')).display,duplicada:document.querySelectorAll('.contexto-comercial,.contexto-moneda').length!==1,redundante:document.body.textContent.includes('ESPACIO DE TRABAJO')||document.body.textContent.includes('Gestión de ventas y cobranzas')};})()`);
      assert(cabecera.texto==='PEN · America/Lima'&&cabecera.visible&&!cabecera.duplicada&&!cabecera.redundante,'Etiqueta ausente o duplicada a '+width);
      assert(width<=760||cabecera.barra==='none','Franja superior redundante a '+width);
      assert(width<768||(cabecera.mismaFila&&cabecera.orden),'Etiqueta no alineada junto a Nuevo cliente a '+width);
      if([1280,375,320].includes(width)){
        const shot=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});await writeFile(join(carpeta,'clientes-'+width+'.png'),Buffer.from(shot.data,'base64'));
        await evaluar("document.querySelector('app-clientes footer').scrollIntoView()");
        const pie=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});await writeFile(join(carpeta,'clientes-pie-'+width+'.png'),Buffer.from(pie.data,'base64'));await evaluar('window.scrollTo(0,0)');
      }
    }
    const accesibilidad=await comando('Accessibility.getFullAXTree');
    assert(accesibilidad.nodes.some(n=>!n.ignored&&n.role?.value==='table')&&accesibilidad.nodes.filter(n=>!n.ignored&&n.role?.value==='columnheader').length===3,'La tabla móvil debe conservar sus encabezados accesibles');
    await evaluar("document.querySelector('app-clientes .nuevo-cliente').focus()");
    await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Tab',code:'Tab',windowsVirtualKeyCode:9});await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Tab',code:'Tab',windowsVirtualKeyCode:9});
    assert(await evaluar("document.activeElement.matches('input[name=nombre]:focus-visible')&&parseFloat(getComputedStyle(document.activeElement).outlineWidth)>=3"),'Falta foco de teclado');
    await buscar('ficticia 02');assert(ultima().get('nombre')==='ficticia 02'&&!ultima().has('dni'),'Filtro de nombre incorrecto');assert(await evaluar("document.querySelectorAll('app-clientes tbody tr').length===1"),'Nombre parcial no aplicado');
    await buscar('','00000000003');assert(!ultima().has('nombre')&&ultima().get('dni')==='00000000003','Documento incorrecto');assert(await evaluar("document.querySelector('app-clientes tbody a').getAttribute('href')==='/app/clientes/3'"),'Documento no exacto');
    await buscar('ficticia 02','00000000002');assert(ultima().has('nombre')&&ultima().has('dni'),'No se combinan filtros');assert(await evaluar("document.querySelectorAll('app-clientes tbody tr').length===1"),'Combinación incorrecta');
    await buscar('ficticia 03','00000000002');assert(await evaluar("!!document.querySelector('app-clientes .vacio')&&!document.querySelector('app-clientes tbody')"),'Debe respetarse AND, no OR');
    await evaluar("document.querySelector('app-clientes .limpiar').click()");await listar();assert(!ultima().has('nombre')&&!ultima().has('dni'),'Limpiar no conserva contrato');
    let antes=contar();await evaluar("document.querySelector('app-clientes .actualizar').click()");await esperar(()=>contar()===antes+1);await listar();
    await evaluar("[...document.querySelectorAll('app-clientes footer button')].find(b=>b.textContent==='Siguiente').click()");await esperar(()=>evaluar("document.querySelectorAll('app-clientes tbody tr').length===7"));assert(ultima().get('page')==='1','Página incorrecta');
    assert(await evaluar("[...document.querySelectorAll('app-clientes footer button')].find(b=>b.textContent==='Siguiente').disabled"),'Se inventó hasNext');
    await evaluar("[...document.querySelectorAll('app-clientes footer button')].find(b=>b.textContent==='Anterior').click()");await listar();assert(ultima().get('page')==='0','Anterior incorrecto');
    for(const size of [50,100,20]){
      await evaluar(`{const s=document.querySelector('app-clientes select');s.value=[...s.options].find(o=>o.textContent==='${size}').value;s.dispatchEvent(new Event('change',{bubbles:true}));}`);
      await esperar(()=>ultima().get('size')===String(size));await esperar(()=>evaluar(`document.querySelectorAll('app-clientes tbody tr').length===${size===20?20:27}`));assert(ultima().get('page')==='0','Tamaño debe reiniciar página');
    }
    demoraSiguiente=800;await evaluar("document.querySelector('app-clientes .actualizar').click()");
    await esperar(()=>evaluar("!!document.querySelector('app-clientes [role=status]')&&document.querySelector('app-clientes [role=status]').textContent.includes('Cargando clientes')"));
    assert(await evaluar("document.querySelector('app-clientes .actualizar').disabled&&[...document.querySelectorAll('app-clientes footer button')].every(b=>b.disabled)"),'Carga permite paginación inválida');await listar();
    errorSiguiente=503;await evaluar("document.querySelector('app-clientes .actualizar').click()");await esperar(()=>evaluar("!!document.querySelector('app-clientes [role=alert]')"));
    assert(await evaluar("!document.querySelector('app-clientes tbody')&&!document.querySelector('app-clientes').textContent.includes('detalle-privado-simulado')"),'Error muestra datos antiguos o privados');
    await evaluar("document.querySelector('app-clientes [role=alert] button').click()");await listar();
    await evaluar("document.querySelector('app-clientes tbody a').click()");await esperar(()=>evaluar("location.pathname==='/app/clientes/1'&&!!document.querySelector('app-ficha-cliente .identidad')"));
    await comando('Page.navigate',{url:'http://localhost:4200/app/clientes'});await listar();
    await evaluar("document.querySelector('app-clientes .nuevo-cliente').click()");await esperar(()=>evaluar("location.pathname==='/app/clientes/nuevo'&&!!document.querySelector('#cliente-nombre')"));
    assert(await evaluar("!!document.querySelector('.barra-movil .contexto-moneda')&&!document.querySelector('.contexto-comercial')"),'El formulario ajeno al ajuste debe conservar su contexto original');
    await evaluar("[...document.querySelectorAll('app-cliente-formulario button')].find(b=>b.textContent.trim()==='Cancelar').click()");await listar();
    for(const perfil of ['LECTOR','VENDEDOR']){rol=perfil;await comando('Page.reload');await listar();assert(await evaluar(`!!document.querySelector('app-clientes .nuevo-cliente')===${perfil!=='LECTOR'}`),'Permiso de creación alterado para '+perfil);}
    assert(fallos.length===0,fallos.join('; '));assert(peticiones.every(p=>p.method==='GET'),'El ensayo realizó escrituras');
    const resultado={resultado:'OK',transporte:'HTTP simulado, sin backend ni SQL',viewports,carpeta,comprobaciones:['nombre','documento exacto','filtros AND','limpiar','actualizar','páginas','20/50/100','carga','vacío','error/reintento','crear sin guardar','detalle','roles','teclado','sin saldos']};
    await writeFile(join(carpeta,'resultado.json'),JSON.stringify(resultado,null,2));console.log(JSON.stringify(resultado,null,2));
  }
  return {responder,ejecutar,perfil:valor=>{rol=valor;},estadoCliente:(id,activo)=>{filas.find(c=>c.id===id).activo=activo;}};
}
