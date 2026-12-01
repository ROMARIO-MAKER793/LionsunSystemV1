// UI real en localhost, API siempre interceptada por el lanzador. Sin SQL.
import { mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
import { simulacionFichaVisual } from './ficha-visual-chrome.mjs';
const carpeta = resolve('.local/cobranzas-visual-' + Date.now());
const resultados = [];

export async function capturarCobranzasVisual({comando,evaluar,assert}, etapa, selector) {
  await mkdir(carpeta,{recursive:true});
  const tamanos=[];
  for(const width of [1440,1280,1024,768,375,320]) {
    await comando('Emulation.setDeviceMetricsOverride',{width,height:1000,deviceScaleFactor:1,mobile:width<=760});
    await evaluar('window.scrollTo(0,0)');
    const estado=await evaluar(`(() => {
      const host=document.querySelector('app-cobranzas,app-registro-cobranza,app-aplicacion-credito'),r=host.getBoundingClientRect(),m=document.querySelector('main').getBoundingClientRect(),ms=getComputedStyle(document.querySelector('main')),z=document.querySelector('.contexto-comercial'),zr=z?.getBoundingClientRect();
      return {width:innerWidth,ruta:location.pathname,titulo:document.querySelector('main h1')?.textContent,titulos:document.querySelectorAll('main h1').length,
        overflow:document.documentElement.scrollWidth>innerWidth+1,contextos:document.querySelectorAll('.contexto-comercial,.contexto-moneda').length,
        etiqueta:z?.textContent,visible:!!zr&&zr.width>0&&zr.height>0,barra:getComputedStyle(document.querySelector('.barra-movil')).display,
        formulario:!!document.querySelector('app-registro-cobranza,app-aplicacion-credito'),centro:r.left+r.width/2,centroContenido:(m.left+parseFloat(ms.paddingLeft)+m.right-parseFloat(ms.paddingRight))/2,
        campos:[...host.querySelectorAll('input:not([type=hidden]),select,textarea')].filter(e=>!e.closest('fieldset[disabled]')).every(e=>{const b=e.getBoundingClientRect();return b.width>0&&b.height>0;}),
        confirmacion:host.querySelector('.confirmacion')?getComputedStyle(host.querySelector('.confirmacion')).display:null};
    })()`);
    assert(!estado.overflow&&estado.titulos===1,'Desbordamiento/cabecera: '+JSON.stringify(estado));
    assert(estado.contextos===1&&estado.etiqueta==='PEN · America/Lima'&&estado.visible,'Contexto duplicado o ausente');
    assert(width<=760||estado.barra==='none','La barra redundante sigue visible');
    if(estado.formulario) assert(Math.abs(estado.centro-estado.centroContenido)<1,'Formulario no centrado');
    assert(estado.campos,'Hay campos ocultos');
    tamanos.push(estado);
    if([1440,768,375,320].includes(width)) {
      if(selector) await evaluar(`document.querySelector(${JSON.stringify(selector)}).scrollIntoView()`);
      const shot=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});
      await writeFile(join(carpeta,etapa+'-'+width+'.png'),Buffer.from(shot.data,'base64'));
    }
  }
  resultados.push({etapa,tamanos});
  await writeFile(join(carpeta,'resultado.json'),JSON.stringify({resultado:'OK',alcance:'Etapas de UI capturadas; la salida del lanzador confirma el flujo completo',transporte:'API ficticia, sin SQL',resultados},null,2));
  console.log(JSON.stringify({resultado:'OK',etapa,carpeta,viewports:tamanos.map(t=>t.width)}));
  await comando('Emulation.setDeviceMetricsOverride',{width:375,height:900,deviceScaleFactor:1,mobile:true});
  await evaluar('window.scrollTo(0,0)');
}

export function simulacionCobranzasVisual() {
  const base=simulacionFichaVisual(),peticiones=[],fallos=[];
  let rol='ADMINISTRADOR',fallar=false;
  const devolver=(v,status=200)=>({status,body:JSON.stringify(v)});
  function responder(r,u) {
    peticiones.push({method:r.method,path:u.pathname});
    if(r.method!=='GET'){fallos.push('Intento de escritura');return devolver({},405);}
    if(u.pathname==='/api/auth/me')return devolver({id:1,nombre:'Revisión ficticia de Cobranzas',username:'fixture-visual',rol,activo:true});
    if(/^\/api\/clientes\/\d+\/cobranzas$/.test(u.pathname)&&u.pathname!=='/api/clientes/1/cobranzas') {
      if(fallar){fallar=false;return devolver({},503);}
      return devolver({content:[],page:0,size:20,hasNext:false});
    }
    return base.responder(r,u);
  }
  async function ejecutar(h) {
    const {comando,evaluar,esperar,assert}=h;
    await comando('Page.navigate',{url:'http://localhost:4200/app/cobranzas'});
    await esperar(()=>evaluar("!!document.querySelector('app-cobranzas .cabecera-modulo')"));
    assert(peticiones.every(p=>p.path.startsWith('/api/auth/')),'Se consultaron pagos sin cliente');
    await capturarCobranzasVisual(h,'sin-cliente');
    await evaluar("{const e=document.querySelector('#cobranza-cliente');e.value='Empresa';e.dispatchEvent(new Event('input'));document.querySelector('app-cobranzas form').requestSubmit();}");
    await esperar(()=>evaluar("document.querySelectorAll('.clientes button').length===20"));
    await capturarCobranzasVisual(h,'clientes-encontrados');
    await evaluar("document.querySelector('.clientes button').click()");
    await esperar(()=>evaluar("document.querySelectorAll('app-cobranzas .pago').length===2"));
    assert(await evaluar("[...document.querySelectorAll('.pago .importe')].map(e=>e.textContent.replace(/[^0-9.]/g,'')).join('|')==='130.00|40.00'"),'Importes originales alterados');
    assert(await evaluar("!!document.querySelector('.estado-pago.revertido svg')&&document.querySelector('.reversion').textContent.includes('El importe original se conserva')"),'Falta estado y advertencia de reversión');
    await capturarCobranzasVisual(h,'historial-con-pagos','.cliente-historial');
    await capturarCobranzasVisual(h,'pago-revertido','.pago:has(.estado-pago.revertido)');
    await evaluar("document.querySelector('.pago details').open=true");
    await capturarCobranzasVisual(h,'aplicaciones','.pago details');
    await evaluar("document.querySelectorAll('.clientes button')[1].click()");
    await esperar(()=>evaluar("document.querySelectorAll('.pago').length===0&&document.body.textContent.includes('No hay cobranzas')"));
    await capturarCobranzasVisual(h,'sin-pagos','.cliente-historial');
    fallar=true;await evaluar("document.querySelector('.cliente-historial button').click()");
    await esperar(()=>evaluar("!!document.querySelector('app-cobranzas .error')"));
    await evaluar("document.querySelector('app-cobranzas .error button').click()");
    await esperar(()=>evaluar("!document.querySelector('app-cobranzas .error')"));
    for(const perfil of ['VENDEDOR','LECTOR']) {
      rol=perfil;await comando('Page.reload');
      await esperar(()=>evaluar("!!document.querySelector('#cobranza-cliente')"));
      assert(await evaluar(`document.querySelectorAll('.operaciones-principales a').length===${perfil==='VENDEDOR'?2:0}`),'Acciones indebidas para '+perfil);
    }
    assert(fallos.length===0&&peticiones.every(p=>p.method==='GET'),'El ensayo visual intentó escrituras');
    console.log(JSON.stringify({resultado:'OK',cobranzas_visual:true,carpeta,roles:['ADMINISTRADOR','VENDEDOR','LECTOR'],escrituras:0}));
  }
  return {responder,ejecutar};
}
