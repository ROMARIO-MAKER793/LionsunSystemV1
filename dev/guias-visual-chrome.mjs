// Evidencias de UI sobre Angular real. El lanzador intercepta toda API con datos ficticios.
import { mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';

const carpeta = resolve('.local/guias-visual-' + Date.now());
const resultados = [];
export async function capturarGuiasVisual({ comando, evaluar, assert }, etapa) {
  await mkdir(carpeta, { recursive: true });
  const tamanos = [];
  for (const width of [1440, 1280, 1024, 768, 375, 320]) {
    await comando('Emulation.setDeviceMetricsOverride', { width, height: 1000, deviceScaleFactor: 1, mobile: width <= 760 });
    await evaluar('window.scrollTo(0,0)');
    const estado = await evaluar(`(() => {
      const host=document.querySelector('app-guias,app-guia-registro,app-guia-detalle'), h=host.getBoundingClientRect(),m=document.querySelector('main').getBoundingClientRect(),s=getComputedStyle(document.querySelector('main'));
      const z=document.querySelector('.contexto-comercial'),zr=z?.getBoundingClientRect();
      return {width:innerWidth,ruta:location.pathname,titulos:document.querySelectorAll('main h1').length,
        titulo:document.querySelector('main h1')?.textContent,overflow:document.documentElement.scrollWidth>innerWidth+1,
        etiqueta:z?.textContent,etiquetaVisible:!!zr&&zr.width>0&&zr.height>0,
        contextos:document.querySelectorAll('.contexto-moneda,.contexto-comercial').length,
        barra:getComputedStyle(document.querySelector('.barra-movil')).display,
        redundante:document.body.textContent.includes('ESPACIO DE TRABAJO')||document.body.textContent.includes('Gestión de ventas y cobranzas'),
        registro:!!document.querySelector('app-guia-registro'),centro:h.left+h.width/2,
        centroContenido:(m.left+parseFloat(s.paddingLeft)+m.right-parseFloat(s.paddingRight))/2,
        columnas:document.querySelector('.campos-registro')?getComputedStyle(document.querySelector('.campos-registro')).gridTemplateColumns.split(' ').length:null,
        svg:document.querySelectorAll('app-guia-detalle .icono-kpi svg').length};
    })()`);
    assert(!estado.overflow && estado.titulos === 1 && !estado.redundante, 'Cabecera/desbordamiento: ' + JSON.stringify(estado));
    assert(estado.etiqueta === 'PEN · America/Lima' && estado.etiquetaVisible && estado.contextos === 1, 'Contexto ausente o duplicado: ' + etapa + ' ' + JSON.stringify(estado));
    assert(width <= 760 || estado.barra === 'none', 'Franja redundante: ' + etapa);
    if (estado.registro) {
      assert(Math.abs(estado.centro-estado.centroContenido)<1, 'Nueva guía no está centrada');
      assert(estado.columnas === (width>600?2:1), 'Columnas incorrectas del formulario');
    }
    if (estado.ruta.match(/\/guias\/\d+$/)) assert(estado.svg === 3, 'Faltan tres SVG financieros');
    tamanos.push(estado);
    if ([1440, 768, 375, 320].includes(width)) {
      const shot = await comando('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false });
      await writeFile(join(carpeta, etapa + '-' + width + '.png'), Buffer.from(shot.data,'base64'));
      if (etapa === 'detalle') {
        await evaluar("document.querySelector('#titulo-aplicaciones').scrollIntoView()");
        const interno=await comando('Page.captureScreenshot',{format:'png',captureBeyondViewport:false});
        await writeFile(join(carpeta,'detalle-aplicaciones-'+width+'.png'),Buffer.from(interno.data,'base64'));
      }
    }
  }
  resultados.push({ etapa, tamanos });
  await writeFile(join(carpeta, 'resultado.json'), JSON.stringify({ resultado:'OK', transporte:'API interceptada con datos ficticios, sin SQL', resultados }, null, 2));
  console.log(JSON.stringify({ etapa, resultado:'OK', carpeta, viewports:tamanos.map(t=>t.width) }));
  await comando('Emulation.setDeviceMetricsOverride', { width: 375, height: 900, deviceScaleFactor: 1, mobile: true });
  await evaluar('window.scrollTo(0,0)');
}
