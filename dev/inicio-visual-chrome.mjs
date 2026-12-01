// Ensayo visual de Inicio con Chrome real y API completamente simulada. No accede a SQL.
// Ejecutar desde la raíz, con Angular disponible en localhost:4200.
import { spawn } from 'node:child_process';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
const profile = resolve('.local/inicio-visual-' + Date.now());
await mkdir(profile, { recursive: true });
const browser = spawn('C:/Program Files/Google/Chrome/Application/chrome.exe', [
  '--headless=new', '--disable-gpu', '--disable-background-networking', '--no-first-run',
  '--remote-debugging-port=0', '--remote-debugging-address=127.0.0.1', '--user-data-dir=' + profile, 'about:blank',
], { windowsHide: true, stdio: 'ignore' });
const pause = ms => new Promise(r => setTimeout(r, ms));
const assert = (value, message) => { if (!value) throw new Error(message); };
let socket, session, sequence = 0, role = 'ADMINISTRADOR', failure = false, rankingFailure = false, emptyRanking = false;
const longName = 'Empresa ficticia de nombre extenso para comprobar identificación completa y navegación individual';
const ranking = [4000,2500,1000,500,123.45].map((debt,i) => ({ clienteId: i + 1, nombre: i === 0 ? longName : `Empresa ficticia ${i + 1}`, deudaPendienteTotal: debt,
  ...(i === 2 ? {} : { ultimoPagoReal: i === 1 ? null : { fechaPago: '2026-11-04', cantidadPagosEnFecha: 2, cantidadRevertidosEnFecha: i === 3 ? 2 : 0 } }),
}));
const pending = new Map(), reports = [], faults = [], views = [];
async function until(fn) {
  const start = Date.now();
  while (Date.now() - start < 20000) { if (await fn()) return; await pause(100); }
  throw new Error('No se completó la comprobación visual en el plazo existente de 20 s.');
}
function call(method, params = {}, global = false) {
  return new Promise((resolve, reject) => {
    const id = ++sequence;
    const timer = setTimeout(() => { pending.delete(id); reject(new Error('CDP no respondió: ' + method)); }, 20000);
    pending.set(id, { resolve, reject, timer });
    socket.send(JSON.stringify({ id, method, params, ...(!global && session ? { sessionId: session } : {}) }));
  });
}
async function evaluate(expression) {
  const result = await call('Runtime.evaluate', { expression, returnByValue: true });
  if (result.exceptionDetails) throw new Error('Falló evaluación del DOM.');
  return result.result.value;
}
function respond(request) {
  const url = new URL(request.url);
  let status = 200, data;
  if (request.method !== 'GET') { faults.push('Intento de escritura: ' + url.pathname); return { status: 405, data: {} }; }
  if (url.pathname === '/api/auth/me') data = { id: 1, nombre: 'Persona ficticia de revisión', username: 'visual-ficticio', rol: role, activo: true };
  else if (url.pathname === '/api/auth/csrf') data = { headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'token-simulado-no-utilizable' };
  else {
    reports.push(url.pathname + url.search);
    if (role === 'VENDEDOR') { faults.push('VENDEDOR solicitó un reporte'); return { status: 403, data: {} }; }
    if (url.pathname.endsWith('/resumen')) {
      if (failure) return { status: 503, data: {} };
      data = { ventasPorEntrega: { importeVigenteActual: 12345.67, cantidadGuiasEntregadas: 5 }, cobranzasPeriodo: { neto: 3456.78 }, saldosActuales: { deudaTotal: 8123.45, clientesConDeuda: 5 }, consultadoEn: '2026-12-01T15:00:00Z', zonaNegocio: 'America/Lima' };
    } else if (url.pathname.endsWith('/deudores')) {
      if (url.searchParams.get('orden') !== 'DEUDA' || url.searchParams.get('page') !== '0' || url.searchParams.get('size') !== '5') { faults.push('Parámetros incorrectos del ranking'); return { status: 400, data: {} }; }
      if (rankingFailure) return { status: 503, data: {} };
      data = { clientes: { contenido: emptyRanking ? [] : ranking } };
    }
    else { status = 404; data = {}; faults.push('API inesperada: ' + url.pathname); }
  }
  return { status, data };
}
try {
  let port;
  await until(async () => { try { port = (await readFile(join(profile, 'DevToolsActivePort'), 'utf8')).trim().split(/\r?\n/); return port.length === 2; } catch { return false; } });
  socket = new WebSocket('ws://127.0.0.1:' + port[0] + port[1]);
  await new Promise((resolve, reject) => { socket.addEventListener('open', resolve, { once: true }); socket.addEventListener('error', reject, { once: true }); });
  socket.addEventListener('message', event => {
    const message = JSON.parse(event.data);
    if (message.id) {
      const p = pending.get(message.id); if (!p) return;
      clearTimeout(p.timer); pending.delete(message.id);
      if (message.error) p.reject(new Error('CDP rechazó una orden')); else p.resolve(message.result);
    } else if (message.method === 'Fetch.requestPaused') {
      const { status, data } = respond(message.params.request);
      void call('Fetch.fulfillRequest', { requestId: message.params.requestId, responseCode: status, responseHeaders: [{ name: 'Content-Type', value: 'application/json' }], body: Buffer.from(JSON.stringify(data)).toString('base64') }).catch(() => faults.push('Intercepción fallida'));
    } else if (message.method === 'Runtime.exceptionThrown') faults.push('Excepción JavaScript en navegador');
  });
  const { targetId } = await call('Target.createTarget', { url: 'about:blank' }, true);
  ({ sessionId: session } = await call('Target.attachToTarget', { targetId, flatten: true }, true));
  await call('Page.enable'); await call('Runtime.enable');
  await call('Fetch.enable', { patterns: [{ urlPattern: '*/api/*' }] });
  await call('Page.navigate', { url: 'http://localhost:4200/app' });
  await until(() => evaluate("document.querySelectorAll('.tarjetas article').length === 4"));
  assert(reports.length === 2, 'Inicio solo debe consultar resumen y ranking.');
  await until(() => evaluate("document.querySelectorAll('.clientes-deudores li').length === 5"));
  assert(await evaluate(`JSON.stringify([...document.querySelectorAll('.tarjetas article > strong')].map(e=>e.textContent.replace(/[^0-9.-]/g,''))) === JSON.stringify(['12345.67','3456.78','8123.45','5'])`), 'Los KPI no conservan los valores de la respuesta ficticia');
  assert(await evaluate(`document.querySelector('.nombre-cliente').textContent === ${JSON.stringify(longName)} && [...document.querySelectorAll('.nombre-cliente')].every((a,i)=>a.getAttribute('href')==='/app/clientes/'+(i+1))`), 'Nombre truncado o enlaces incorrectos');
  assert(await evaluate(`(() => { const rows=document.querySelectorAll('.clientes-deudores li'); return rows[0].querySelector('time').getAttribute('datetime')==='2026-11-04' && rows[1].textContent.includes('Sin pagos registrados') && !rows[2].querySelector('.ultimo-pago') && rows[3].textContent.includes('Reversiones en esa fecha: 2 de 2 pagos.'); })()`), 'No se distingue último pago, ausencia y reversión');
  for (const width of [1280, 1024, 768, 375, 320]) {
    await call('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width <= 760 });
    await evaluate('window.scrollTo(0,0)');
    await pause(150);
    const layout = await evaluate(`(() => {
      const main = document.querySelector('main'), title = main.querySelector('h1'), refresh = document.querySelector('.actualizar'), cards = document.querySelector('.tarjetas'), hero = document.querySelector('.banner-visual');
      const rect = el => { const r = el.getBoundingClientRect(); return { x: r.x, y: r.y, right: r.right, bottom: r.bottom, height: r.height }; };
      return { width: innerWidth, overflow: document.documentElement.scrollWidth > innerWidth + 1, h1: title?.textContent, headings: main.querySelectorAll('h1').length, duplicateHeader: !!main.querySelector('.cabecera'), workspace: main.textContent.includes('ESPACIO DE TRABAJO') || !!document.querySelector('.rotulo-nav'), refresh: rect(refresh), cards: rect(cards), hero: rect(hero), heroText: hero.textContent.trim(), controls: [...document.querySelectorAll('.periodos button')].map(b => ({ height: b.getBoundingClientRect().height, cursor: getComputedStyle(b).cursor })), active: document.querySelectorAll('.periodos button[aria-pressed=true]').length };
    })()`);
    assert(!layout.overflow, 'Desbordamiento a ' + width);
    assert(layout.h1 === 'Resumen comercial' && layout.headings === 1 && !layout.duplicateHeader && !layout.workspace, 'Jerarquía duplicada a ' + width);
    assert(layout.refresh.bottom < layout.cards.y, 'Actualizar debe permanecer encima de los KPI');
    assert(layout.cards.y < (width > 760 ? 300 : 470), 'Los KPI quedan demasiado abajo a ' + width);
    assert(layout.hero.height <= (width > 760 ? 64 : 48) && !layout.heroText, 'Banner excesivo o con texto');
    assert(layout.active === 1 && layout.controls.every(b => b.height >= 44 && b.cursor === 'pointer'), 'Selector no usable');
    assert(await evaluate(`(() => { const list=document.querySelector('.ranking').getBoundingClientRect(), cards=document.querySelector('.tarjetas').getBoundingClientRect(); return Math.abs(list.width-cards.width)<1 && !document.querySelector('.detalle') && getComputedStyle(document.querySelector('.nombre-cliente')).textOverflow!=='ellipsis'; })()`), 'El ranking debe ocupar todo el ancho sin los bloques antiguos');
    views.push(layout);
    if ([1280, 375, 320].includes(width)) {
      const screenshot = await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false });
      await writeFile(join(profile, 'inicio-' + width + '.png'), Buffer.from(screenshot.data, 'base64'));
      await evaluate("document.querySelector('.ranking').scrollIntoView()");
      const listScreenshot = await call('Page.captureScreenshot', { format: 'png', captureBeyondViewport: false });
      await writeFile(join(profile, 'ranking-' + width + '.png'), Buffer.from(listScreenshot.data, 'base64'));
      await evaluate('window.scrollTo(0,0)');
    }
  }
  await evaluate("document.querySelector('.periodos button').focus()");
  await call('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 });
  await call('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Tab', code: 'Tab', windowsVirtualKeyCode: 9 });
  assert(await evaluate("document.activeElement.matches('.periodos button:focus-visible') && parseFloat(getComputedStyle(document.activeElement).outlineWidth)>=3"), 'Falta foco visible por teclado en el selector');
  assert(await evaluate("getComputedStyle(document.querySelector('.periodos button[aria-pressed=true]')).backgroundColor !== getComputedStyle(document.querySelector('.periodos button[aria-pressed=false]')).backgroundColor"), 'No hay diferencia visual del período activo');
  await evaluate("document.querySelector('.menu').click()");
  await until(() => evaluate("document.querySelector('dialog').open && !!document.querySelector('dialog nav a')"));
  await call('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
  await call('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
  await until(() => evaluate("!document.querySelector('dialog').open && document.activeElement === document.querySelector('.menu')"));
  await evaluate("[...document.querySelectorAll('.periodos button')].find(b=>b.textContent.trim()==='Ayer').click()");
  await until(() => evaluate("document.querySelector('.periodos button[aria-pressed=true]')?.textContent.trim()==='Ayer' && document.querySelectorAll('.tarjetas article').length === 4"));
  let before = reports.length;
  await evaluate("document.querySelector('.actualizar').click()");
  await until(() => reports.length >= before + 2);
  await until(() => evaluate("document.querySelectorAll('.tarjetas article').length === 4"));
  emptyRanking = true;
  await evaluate("document.querySelector('.actualizar').click()");
  await until(() => evaluate("!!document.querySelector('.sin-clientes') && !document.querySelector('.nombre-cliente') && document.querySelectorAll('.tarjetas article').length===4"));
  emptyRanking = false; rankingFailure = true;
  await evaluate("document.querySelector('.actualizar').click()");
  await until(() => evaluate("!!document.querySelector('.ranking [role=alert]') && !document.querySelector('.clientes-deudores') && document.querySelectorAll('.tarjetas article').length===4"));
  rankingFailure = false;
  failure = true;
  await evaluate("document.querySelector('.actualizar').click()");
  await until(() => evaluate("!!document.querySelector('app-inicio [role=alert]') && !document.querySelector('.tarjetas')"));
  failure = false; role = 'LECTOR';
  await call('Page.navigate', { url: 'http://localhost:4200/app' });
  await until(() => evaluate("document.querySelectorAll('.tarjetas article').length === 4"));
  before = reports.length; role = 'VENDEDOR';
  await call('Page.navigate', { url: 'http://localhost:4200/app' });
  await until(() => evaluate("!!document.querySelector('.operativo')"));
  assert(reports.length === before, 'Se consultaron datos financieros como VENDEDOR');
  assert(await evaluate("!document.querySelector('.tarjetas') && !document.querySelector('nav a[href=\"/app/reportes\"]')"), 'Se mostraron reportes al VENDEDOR');
  assert(faults.length === 0, faults.join('; '));
  const result = { resultado: 'OK', transporte: 'API simulada, sin backend ni SQL', roles: ['ADMINISTRADOR', 'LECTOR', 'VENDEDOR'], views, screenshots: profile };
  await writeFile(join(profile, 'resultado.json'), JSON.stringify(result, null, 2));
  console.log(JSON.stringify(result, null, 2));
} finally {
  if (socket?.readyState === WebSocket.OPEN) { try { await call('Browser.close', {}, true); } catch {} socket.close(); }
  for (const p of pending.values()) clearTimeout(p.timer);
  browser.kill();
}
