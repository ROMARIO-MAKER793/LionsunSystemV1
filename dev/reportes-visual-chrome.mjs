import { mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
const carpeta=resolve('.local/reportes-visual-'+Date.now()),resultados=[];
export async function capturarReportesVisual(h,etapa,selector) {
  const {comando,evaluar,esperar,assert}=h;
  await mkdir(carpeta,{recursive:true});
  const tamanos=[];
  for(const width of [1440,1280,1024,768,375,320]) {
    await comando('Emulation.setDeviceMetricsOverride',{width,height:1000,deviceScaleFactor:1,mobile:width<=760});
    await evaluar('window.scrollTo(0,0)');
    const estado=await evaluar(`(() => {const z=document.querySelector('.contexto-comercial'),r=z?.getBoundingClientRect();return {width:innerWidth,ruta:location.pathname,
      overflow:document.documentElement.scrollWidth>innerWidth+1,titulos:document.querySelectorAll('main h1').length,contextos:document.querySelectorAll('.contexto-moneda,.contexto-comercial').length,
      etiqueta:z?.textContent,visible:!!r&&r.width>0&&r.height>0,barra:getComputedStyle(document.querySelector('.barra-movil')).display,
      pestanas:document.querySelectorAll('app-reportes-nav nav a').length,seleccion:document.querySelectorAll('app-reportes-nav nav a[aria-current=page]').length,
      barras:document.querySelectorAll('app-barras-reporte g').length,errorGrafico:!!document.querySelector('app-barras-reporte [role=alert]')};})()`);
    assert(!estado.overflow&&estado.titulos===1,'Desbordamiento o cabecera: '+JSON.stringify(estado));
    assert(estado.contextos===1&&estado.etiqueta==='PEN · America/Lima'&&estado.visible,'Contexto ausente/duplicado');
    assert(estado.pestanas===4&&estado.seleccion===1,'Pestañas no conservadas');
    assert(width<=760||estado.barra==='none','Franja redundante');
    assert(!estado.errorGrafico,'El gráfico contradice el total');
    if(estado.barras) {
      assert(estado.barras===4,'Faltan cuatro barras');
      await evaluar("document.querySelector('app-barras-reporte g').focus()");
      await esperar(()=>evaluar("!!document.querySelector('app-barras-reporte .lectura strong')"));
      assert(await evaluar("document.querySelector('app-barras-reporte .lectura').textContent.includes('S/')&&document.querySelector('app-barras-reporte .lectura').textContent.includes('Lima')"),'Tooltip sin importe/fecha');
      await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
      await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
      await esperar(()=>evaluar("!document.querySelector('app-barras-reporte .lectura strong')"));
      await evaluar("document.querySelectorAll('app-barras-reporte g')[1].dispatchEvent(new MouseEvent('click',{bubbles:true}))");
      await esperar(()=>evaluar("document.querySelectorAll('app-barras-reporte g')[1].getAttribute('aria-pressed')==='true'"));
      const importes=await evaluar(`(() => {const centimos=s=>BigInt(s.replace(/[^0-9.-]/g,'').replace('.','')),suma=[...document.querySelectorAll('app-barras-reporte dl dd')].reduce((s,e)=>s+centimos(e.textContent),0n),total=document.querySelector('app-deudas .resumen dd,app-body-secret .total p');return {suma:suma.toString(),total:centimos(total.textContent).toString()};})()`);
      assert(importes.suma===importes.total,'Barras distintas al indicador');
      if(width===375&&['deudas-barras','body-secret-resumen'].includes(etapa)) {
        await evaluar("document.querySelector('app-barras-reporte').scrollIntoView()");
        const tooltip=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});
        await writeFile(join(carpeta,etapa+'-interaccion-375.png'),Buffer.from(tooltip.data,'base64'));
      }
      await evaluar('document.activeElement.blur()');
    }
    tamanos.push(estado);
    if([1440,768,375,320].includes(width)) {
      if(selector)await evaluar(`document.querySelector(${JSON.stringify(selector)}).scrollIntoView()`);
      else await evaluar('window.scrollTo(0,0)');
      const shot=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});
      await writeFile(join(carpeta,etapa+'-'+width+'.png'),Buffer.from(shot.data,'base64'));
    }
  }
  resultados.push({etapa,tamanos});
  await writeFile(join(carpeta,'resultado.json'),JSON.stringify({resultado:'OK',alcance:'Capturas y verificaciones de UI con API ficticia; salida del lanzador confirma flujo completo',resultados},null,2));
  console.log(JSON.stringify({resultado:'OK',etapa,carpeta}));
  await comando('Emulation.setDeviceMetricsOverride',{width:375,height:900,deviceScaleFactor:1,mobile:true});
  await evaluar('window.scrollTo(0,0)');
}
