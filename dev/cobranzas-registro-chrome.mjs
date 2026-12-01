// Solo fixtures en memoria. Reutiliza Chrome/CDP e interceptación de TODA API del ensayo existente.
export function simulacionRegistroCobranza() {
  let rol = 'VENDEDOR', token = '', tokens = 0, perder = true, cambios = 0;
  const intentos = [], fallos = [], recibos = new Map(), pagos = [];
  const fecha = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Lima', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
  const cliente = { id: 50, nombre: 'UX052 solo simulación Chrome', documento: null, activo: true };
  const guia = { id: 120, clienteId: 50, numeroGuia: '000029', importeVigente: 100, saldoPendiente: 100, fechaEntrega: '2026-01-01', estado: 'VIGENTE' };
  const devolver = (datos, status = 200) => ({ status, body: JSON.stringify(datos) });
  const pagina = content => ({ content, page: 0, size: 20, hasNext: false });
  function responder(request, url) {
    const ruta = url.pathname, cabecera = n => Object.entries(request.headers).find(([k]) => k.toLowerCase() === n.toLowerCase())?.[1];
    if (request.method === 'GET') {
      if (ruta === '/api/auth/me') return devolver({ id: 1, nombre: 'Prueba UX052', username: 'fixture', rol, activo: true });
      if (ruta === '/api/auth/csrf') { token = 'csrf-ux052-fixture-' + (++tokens); return devolver({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token }); }
      if (ruta === '/api/clientes') return devolver([cliente]);
      if (ruta === '/api/clientes/50/credito') return devolver({ ...pagina([]), clienteId: 50, creditoDisponibleTotal: cambios >= 3 ? 70 : 40 });
      if (ruta === '/api/clientes/50/guias') return devolver(pagina([guia, { ...guia, id: 121, numeroGuia: '000030' }]));
      if (ruta === '/api/clientes/50/cobranzas') return devolver(pagina([...pagos].reverse()));
      if (/^\/api\/cobranzas\/\d+$/.test(ruta)) {
        const p = pagos.find(p => p.cobranzaId === Number(ruta.split('/')[3])); if (p) return devolver(p);
      }
    }
    if (ruta === '/api/auth/logout' && request.method === 'POST') return devolver(null, 204);
    if (ruta === '/api/cobranzas' && request.method === 'POST') {
      const clave = cabecera('Idempotency-Key'), cuerpo = request.postData;
      intentos.push({ clave, cuerpo, token: cabecera('X-XSRF-TOKEN') });
      if (!clave || cabecera('X-XSRF-TOKEN') !== token || cabecera('Authorization')) { fallos.push('Protección ausente'); return devolver({ codigo: 'CSRF_INVALIDO' }, 403); }
      if (rol === 'LECTOR') return devolver({}, 403);
      if (recibos.has(clave)) {
        const anterior = recibos.get(clave); if (anterior.cuerpo !== cuerpo) { fallos.push('Replay modificado'); return devolver({}, 409); } return anterior.respuesta;
      }
      const d = JSON.parse(cuerpo);
      const campos = ['clienteId','monto','metodoPago','fechaPago','modoDistribucion','guiaId','referencia','observaciones'];
      if (Object.keys(d).some(k => !campos.includes(k)) || d.clienteId !== 50 || !['FIFO','GUIA'].includes(d.modoDistribucion) || (d.modoDistribucion === 'GUIA' ? d.guiaId !== 120 : d.guiaId !== undefined)) {
        fallos.push('Cuerpo fuera de contrato'); return devolver({}, 400);
      }
      // Respuestas fijas; no se implementa distribución ni conciliación financiera en el simulador.
      const credito = d.monto === 130, simple = d.modoDistribucion === 'GUIA' && !credito;
      const r = { versionContrato: credito ? 4 : simple ? 1 : 2, operacionId: 900 + cambios, cobranzaId: 91 + cambios, pagoId: 92 + cambios,
        codigoPago: 'PAGO-FIXTURE-' + cambios, monto: d.monto, metodoPago: d.metodoPago, fechaPago: d.fechaPago, fechaAplicacion: fecha };
      if (simple) Object.assign(r, { aplicacionId: 193, importeAplicado: 80, saldoPendiente: 20 });
      else Object.assign(r, { aplicaciones: [{ aplicacionId: 193, guiaId: 120, importeAplicado: credito ? 100 : 80, saldoPendiente: credito ? 0 : 20 }] });
      if (credito) Object.assign(r, { modoDistribucion: d.modoDistribucion, importeTotalAplicado: 100, creditoGenerado: 30, actorId: 1, registradoEn: '2026-11-27T12:00:00Z' });
      const respuesta = devolver(r, 201); recibos.set(clave, { cuerpo, respuesta }); cambios++;
      pagos.push({ cobranzaId: r.cobranzaId, cliente: { id: 50, nombre: cliente.nombre }, pago: { pagoId: r.pagoId, codigoPago: r.codigoPago, monto: d.monto, fechaPago: d.fechaPago, estado: 'VIGENTE' } });
      if (perder) { perder = false; return { perderRespuesta: true }; }
      return respuesta;
    }
    fallos.push('Ruta inesperada ' + request.method + ' ' + ruta); return devolver({}, 404);
  }
  return { responder, intentos, fallos, get cambios() { return cambios; }, perfil: valor => { rol = valor; } };
}

export async function ensayarRegistroCobranza({ comando, evaluar, esperar, assert, sim, capturar }) {
  const captura=async(etapa,selector)=>{if(capturar)await capturar({comando,evaluar,assert},etapa,selector);};
  let primeraVista=true;
  const boton = texto => `[...document.querySelectorAll('app-registro-cobranza button')].find(b=>b.textContent.trim()===${JSON.stringify(texto)})`;
  const pulsar = texto => evaluar(`${boton(texto)}.click()`);
  const listo = () => evaluar("!!document.querySelector('#pago-monto')");
  const valor = (id, valor) => evaluar(`{const e=document.getElementById(${JSON.stringify(id)});e.value=${JSON.stringify(valor)};e.dispatchEvent(new Event(e.tagName==='SELECT'?'change':'input',{bubbles:true}));}`);
  const confirmar = () => evaluar("{const e=document.querySelector('#pago-confirmar');if(!e.checked)e.click();}");
  async function nueva() {
    await comando('Page.navigate', { url: 'http://localhost:4200/app/cobranzas' });
    await esperar(() => evaluar("!!document.querySelector('a[href=\"/app/cobranzas/nueva\"]')"));
    await evaluar("document.querySelector('a[href=\"/app/cobranzas/nueva\"]').click()"); await esperar(listo);
    if(primeraVista){await captura('nueva-sin-cliente');primeraVista=false;}
    await valor('pago-cliente','UX052'); await pulsar('Buscar clientes');
    await esperar(() => evaluar("document.querySelectorAll('app-registro-cobranza .clientes button').length===1"));
    await evaluar("document.querySelector('app-registro-cobranza .clientes button').click()");
    await esperar(() => evaluar("document.querySelector('app-registro-cobranza')?.textContent.includes('S/ 40.00')"));
  }
  async function responsive() {
    for (const width of [1280,375,320]) {
      await comando('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:width<760});
      assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'),'Registro de cobranzas desborda');
    }
  }
  await nueva(); await responsive();
  await captura('nueva-cliente-elegido');
  await valor('pago-monto','80.00'); await confirmar();
  await captura('nueva-confirmacion','.confirmacion');
  await esperar(() => evaluar(`${boton('Guardar cobranza')}?.disabled===false`));
  await evaluar("document.querySelector('app-registro-cobranza form').requestSubmit();document.querySelector('app-registro-cobranza form').requestSubmit()");
  await esperar(() => evaluar("document.querySelector('app-registro-cobranza .error')?.textContent.includes('No se pudo confirmar')"));
  assert(sim.intentos.length===1 && sim.cambios===1,'Doble envío o reintento automático');
  await captura('nueva-resultado-incierto','.error');
  await pulsar('Consultar sin reenviar'); await esperar(() => evaluar("!!document.querySelector('section[aria-label=\"Evidencia de consulta\"]')"));
  assert(sim.intentos.length===1 && await evaluar("!document.querySelector('.recibo') && document.querySelector('app-registro-cobranza fieldset').disabled"),'GET adoptó un pago o desbloqueó el intento');
  await esperar(() => evaluar(`${boton('Reintentar mismo envío')}?.disabled===false`)); await pulsar('Reintentar mismo envío');
  await esperar(() => evaluar("!!document.querySelector('.recibo') && document.querySelector('app-registro-cobranza').textContent.includes('Estado actual del pago confirmado')"));
  assert(sim.intentos.length===2 && sim.cambios===1 && sim.intentos[0].clave===sim.intentos[1].clave && sim.intentos[0].cuerpo===sim.intentos[1].cuerpo && sim.intentos[0].token!==sim.intentos[1].token,'Replay no conserva identidad o CSRF no renovado');
  await captura('recibo-pago','.recibo');
  await responsive();
  await nueva(); await valor('pago-modo','GUIA');
  await esperar(() => evaluar("document.querySelectorAll('.guias button').length===2"));
  assert(await evaluar("document.querySelector('.guias button').textContent.includes('000029') && document.querySelector('.guias button').textContent.includes('100.00')"),'Guía no conserva número/importe');
  await evaluar("document.querySelector('.guias button').click()"); await valor('pago-monto','80'); await valor('pago-metodo','YAPE'); await confirmar();
  await captura('nueva-prioridad-guia','.guias');
  await pulsar('Guardar cobranza'); await esperar(() => evaluar("!!document.querySelector('.recibo') && document.querySelector('app-registro-cobranza').textContent.includes('Estado actual del pago confirmado')"));
  assert(await evaluar("document.querySelector('.recibo').textContent.includes('Yape') && document.querySelector('.recibo').textContent.includes('20.00')"),'Recibo v1 parcial incorrecto');
  await nueva(); await valor('pago-monto','130'); await valor('pago-metodo','TRANSFERENCIA_BCP'); await confirmar(); await pulsar('Guardar cobranza');
  await esperar(() => evaluar("!!document.querySelector('.recibo') && document.querySelector('app-registro-cobranza').textContent.includes('S/ 70.00')"));
  assert(await evaluar("document.querySelector('.recibo').textContent.includes('S/ 130.00') && document.querySelector('.recibo').textContent.includes('S/ 30.00') && document.querySelectorAll('.recibo').length===1"),'Crédito v4 se duplicó como ingreso');
  await responsive(); await evaluar("document.querySelector('.menu').click()"); await esperar(() => evaluar("document.querySelector('dialog')?.open"));
  await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27}); await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
  await esperar(() => evaluar("!document.querySelector('dialog').open && document.activeElement===document.querySelector('.menu')"));
  await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Tab',code:'Tab',windowsVirtualKeyCode:9}); await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Tab',code:'Tab',windowsVirtualKeyCode:9});
  assert(await evaluar("document.activeElement?.tagName!=='BODY'"),'Navegación por teclado sin foco');
  sim.perfil('LECTOR'); await comando('Page.navigate',{url:'http://localhost:4200/app/cobranzas'}); await esperar(() => evaluar("!!document.querySelector('#cobranza-cliente')"));
  assert(await evaluar("!document.querySelector('a[href=\"/app/cobranzas/nueva\"]')"),'LECTOR ve escritura');
  await comando('Page.navigate',{url:'http://localhost:4200/app/cobranzas/nueva'}); await esperar(() => evaluar("document.querySelector('app-registro-cobranza')?.textContent.includes('No tienes permiso')"));
  assert(await evaluar("!document.querySelector('app-registro-cobranza form')"),'LECTOR abre formulario');
  await evaluar("[...document.querySelectorAll('button')].find(b=>b.textContent.trim()==='Cerrar sesión').click()"); await esperar(() => evaluar("location.pathname==='/login'"));
  assert(await evaluar('localStorage.length===0 && sessionStorage.length===0'),'Pagos o claves persistidos');
  assert(sim.fallos.length===0 && sim.cambios===3 && sim.intentos.length===4,'Escrituras o rutas inesperadas');
  console.log(JSON.stringify({resultado:'OK',registro_cobranzas:true,transporte:'HTTP simulado, sin backend ni SQL',cobranzas_simuladas:3,intentos_post:4,viewports:[1280,375,320],comprobaciones:['FIFO explícito','GUIA prioritaria','recibos v1/v2/v4','aplicaciones parciales','crédito separado','respuesta perdida tras persistir','GET no adopta','replay exacto y CSRF nuevo','doble envío','roles','teclado','logout','sin almacenamiento']}));
}
