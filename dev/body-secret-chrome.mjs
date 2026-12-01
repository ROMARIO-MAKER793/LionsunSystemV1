// Datos ficticios exclusivamente en memoria; toda /api/ se intercepta en el arnés.
import { simulacionRegistroCobranza } from './cobranzas-registro-chrome.mjs';
export function simulacionBodySecret() {
  const base=simulacionRegistroCobranza(); base.perfil('ADMINISTRADOR');
  const peticiones=[],fallos=[];let codigo='',incremento=0;
  const datos=()=>({codigo:'BODY_SECRET',nombre:'Body Secret',moneda:'PEN',consultadoEn:'2026-11-30T10:00:00Z',deudaTotal:100.45+incremento,
    empresas:[0,.10,.20,100.15+incremento].map((deudaPendiente,i)=>({clienteId:101+i,razonSocial:'Empresa ficticia '+(i+1),documento:'2000000000'+(i+1),deudaPendiente,creditoDisponible:(i+1)*10}))});
  function responder(r,u) {
    peticiones.push({metodo:r.method,path:u.pathname});
    if(r.method==='GET'&&u.pathname==='/api/admin/reportes/body-secret')return codigo
      ?{status:503,body:JSON.stringify({codigo})}:{status:200,body:JSON.stringify(datos())};
    if(r.method==='GET'&&u.pathname.startsWith('/api/auth/'))return base.responder(r,u);
    fallos.push('Solicitud inesperada '+u.pathname);return {status:405,body:'{}'};
  }
  async function ejecutar({comando,evaluar,esperar,assert,capturar}) {
    const captura=async(etapa,selector)=>{if(capturar)await capturar({comando,evaluar,esperar,assert},etapa,selector);};
    const navegar=()=>comando('Page.navigate',{url:'http://localhost:4200/app/reportes/body-secret'});
    const listo=()=>esperar(()=>evaluar("document.querySelectorAll('app-body-secret article').length===4"));
    await navegar();await listo();
    assert(await evaluar("document.querySelector('app-body-secret .total').textContent.includes('100.45')"),'Total incorrecto');
    assert(await evaluar("document.querySelector('app-body-secret article').textContent.includes('S/ 0.00')"),'Falta empresa sin deuda');
    for(let i=0;i<4;i++)assert(await evaluar(`!!document.querySelector('app-body-secret a[href="/app/clientes/${101+i}"]')`),'Ficha individual incorrecta');
    await captura('body-secret-resumen');
    await captura('body-secret-empresas','.empresas');
    for(const width of [1280,375,320]) {
      await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});
      assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Desbordamiento de la vista');
    }
    const boton="document.querySelector('app-body-secret button')";
    await evaluar(`${boton}.focus()`);
    assert(await evaluar(`document.activeElement===${boton}`),'Actualizar no recibe foco');
    incremento=100;
    await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',windowsVirtualKeyCode:13,text:'\r'});
    await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13});
    await esperar(()=>evaluar("document.querySelector('app-body-secret .total')?.textContent.includes('200.45')"));
    for(codigo of ['BODY_SECRET_NO_HABILITADO','BODY_SECRET_CONFIGURACION_INVALIDA']) {
      await evaluar(`${boton}.click()`);await esperar(()=>evaluar("!!document.querySelector('app-body-secret [role=alert]')"));
      assert(await evaluar("!document.querySelector('app-body-secret .total')&&!document.querySelector('app-body-secret article')"),'Error muestra deuda parcial');
      await captura(codigo==='BODY_SECRET_NO_HABILITADO'?'body-secret-deshabilitado':'body-secret-invalido');
    }
    codigo='';
    base.perfil('LECTOR');await navegar();await listo();
    assert(await evaluar("!!document.querySelector('app-reportes-nav a[href=\"/app/reportes/body-secret\"]') && document.querySelector('app-body-secret .total').textContent.includes('200.45')"),'Lector sin acceso o saldo alterado');
    for(const rol of ['VENDEDOR']) {
      const antes=peticiones.filter(p=>p.path.endsWith('body-secret')).length;
      base.perfil(rol);await navegar();await esperar(()=>evaluar("document.querySelector('app-body-secret')?.textContent.includes('únicamente')"));
      assert(peticiones.filter(p=>p.path.endsWith('body-secret')).length===antes,'Rol no autorizado consultó');
    }
    assert(peticiones.every(p=>p.metodo==='GET'),'Escritura inesperada');assert(!fallos.length,fallos.join('; '));
    console.log(JSON.stringify({resultado:'OK',bodySecret:true,viewports:[1280,375,320],escrituras:0,transporte:'HTTP simulado, sin backend/SQL'}));
  }
  return {responder,ejecutar};
}
