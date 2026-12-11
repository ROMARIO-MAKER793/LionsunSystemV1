// Ensayo de Chrome contra Angular compilado y un backend efímero de AutenticacionApiIT.
// No admite el backend persistente 8484 ni imprime cookies, cuerpos o credenciales.
import http from 'node:http';
import { readFile, mkdir, readdir, stat } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { resolve, basename, extname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const raiz = resolve(fileURLToPath(new URL('..', import.meta.url)));
const backend = new URL(process.env.LIONSUN_TEST_ORIGIN ?? 'http://invalid/');
if (backend.protocol !== 'http:' || backend.hostname !== '127.0.0.1' || !backend.port || ['8484', '4200', '11433'].includes(backend.port)) throw new Error('Solo backend efímero de integración');
const password = process.env.LIONSUN_TEST_PASSWORD;
if (!password) throw new Error('Falta credencial efímera');
const aperturaHistorica = process.env.LIONSUN_TEST_APERTURA === 'true';
const chrome = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
await stat(chrome);
const dist = join(raiz, 'frontend/dist/frontend/browser');
const archivos = new Set(await readdir(dist));
const carpeta = join(raiz, 'target', 'sec-perf-02-chrome-' + Date.now());
await mkdir(carpeta, { recursive: true });
const resultados = [];
const assert = (condicion, mensaje) => { if (!condicion) throw new Error(mensaje); };
const pausa = ms => new Promise(r => setTimeout(r, ms));
async function esperar(condicion, mensaje, ms = 20000) {
  const inicio = performance.now();
  while (performance.now() - inicio < ms) {
    try { if (await condicion()) return; } catch { /* Contexto DOM transitorio durante navegación. */ }
    await pausa(30);
  }
  throw new Error(mensaje);
}
const servidor = http.createServer(async (req, res) => {
  try {
    const ruta = new URL(req.url, 'http://127.0.0.1');
    if (ruta.pathname.startsWith('/api/')) {
      const proxy = http.request(new URL(req.url, backend), { method: req.method, headers: { ...req.headers, host: backend.host } }, r => {
        res.writeHead(r.statusCode, r.headers); r.pipe(res);
      });
      proxy.on('error', () => { res.writeHead(502); res.end(); }); req.pipe(proxy); return;
    }
    const nombre = basename(ruta.pathname);
    const archivo = archivos.has(nombre) ? nombre : 'index.html';
    const tipo = extname(archivo) === '.js' ? 'text/javascript' : extname(archivo) === '.css' ? 'text/css' : 'text/html';
    res.writeHead(200, { 'Content-Type': tipo, 'Cache-Control': 'no-store' }); res.end(await readFile(join(dist, archivo)));
  } catch { res.writeHead(500); res.end(); }
});
await new Promise(r => servidor.listen(0, '127.0.0.1', r));
const origen = 'http://127.0.0.1:' + servidor.address().port;
const entornoChrome = { ...process.env };
delete entornoChrome.LIONSUN_TEST_PASSWORD; delete entornoChrome.LIONSUN_TEST_ORIGIN;
delete entornoChrome.LIONSUN_TEST_APERTURA;
const proceso = spawn(chrome, ['--headless=new', '--disable-gpu', '--disable-background-networking', '--disable-sync', '--no-first-run', '--no-default-browser-check', '--remote-debugging-port=0', '--remote-debugging-address=127.0.0.1', '--user-data-dir=' + carpeta, '--incognito', 'about:blank'], { windowsHide: true, stdio: 'ignore', env: entornoChrome });
let socket;
let sesion;
let contador = 0;
const pendientes = new Map();
const peticiones = [];
async function comando(method, params = {}, global = false, destino = sesion) {
  const id = ++contador;
  return new Promise((resolve, reject) => {
    pendientes.set(id, { resolve, reject });
    socket.send(JSON.stringify({ id, method, params, ...(!global && destino ? { sessionId: destino } : {}) }));
  });
}
async function evaluar(expression) {
  const r = await comando('Runtime.evaluate', { expression, returnByValue: true });
  if (r.exceptionDetails) throw new Error('Falló una comprobación DOM de Chrome');
  return r.result.value;
}
const panelListo = () => evaluar("document.querySelectorAll('.tarjetas article').length === 4 && ![...document.querySelectorAll('[role=status]')].some(e => e.textContent.includes('Cargando'))");
const reportes = () => peticiones.filter(p => p.ruta.startsWith('/api/admin/reportes/')).length;
async function login(usuario, financiero = true) {
  await esperar(() => evaluar("!!document.querySelector('#usuario')"), 'No apareció Login');
  await evaluar("document.querySelector('#usuario').focus()"); await comando('Input.insertText', { text: usuario });
  await evaluar("document.querySelector('#password').focus()"); await comando('Input.insertText', { text: password });
  await evaluar("document.querySelector('form').requestSubmit()");
  await esperar(financiero ? panelListo : () => evaluar("!!document.querySelector('.operativo')"), 'Login o carga de Inicio no terminó');
}
async function logout() {
  await evaluar("document.querySelector('.lateral .salir').click()");
  await esperar(() => evaluar("!!document.querySelector('#usuario')"), 'Logout no llegó al Login');
  assert(await evaluar("document.querySelectorAll('.tarjetas article').length === 0"), 'Datos financieros visibles después de logout');
}
async function probarApertura() {
  await login('admin.apertura');
  await comando('Page.navigate', { url: origen + '/app/guias/nueva' });
  await esperar(() => evaluar("!!document.querySelector('#registro-historica')"), 'No apareció el modo administrativo de apertura');
  await evaluar("document.querySelector('#registro-historica').click()");
  await esperar(() => evaluar("!!document.querySelector('time[datetime=\"2026-11-01\"]')"), 'No se mostró el corte de la base efímera');
  const escribir = (id, valor) => evaluar(`(() => {
    const control = document.getElementById(${JSON.stringify(id)});
    control.value = ${JSON.stringify(valor)};
    control.dispatchEvent(new Event('input', { bubbles: true }));
  })()`);
  await escribir('registro-cliente', 'FICTICIO Chrome apertura');
  await evaluar("document.querySelector('form.busqueda').requestSubmit()");
  await esperar(() => evaluar("!!document.querySelector('.clientes button')"), 'No apareció el cliente ficticio');
  await evaluar("document.querySelector('.clientes button').click()");
  for (const [id, valor] of [
    ['registro-numero', '000130'], ['registro-fecha', '2023-10-15'], ['registro-importe', '600.01'],
    ['apertura-original', '1000.02'], ['apertura-previo', '400.01'],
    ['apertura-referencia', 'fila-ui-130'], ['apertura-motivo', 'Conciliación ficticia'],
  ]) await escribir(id, valor);
  await evaluar("document.querySelector('form.registro [formcontrolname=confirmar]').click()");
  await evaluar("document.querySelector('form.registro').requestSubmit()");
  await esperar(() => evaluar("!!document.querySelector('app-guia-detalle .datos')"), 'La apertura no llegó al detalle');
  const detalle = await evaluar("document.querySelector('app-guia-detalle .datos').textContent");
  assert(detalle.includes('600.01') && detalle.includes('400.01') && detalle.includes('2026-11-01'), 'Detalle histórico discordante');
  assert(peticiones.filter(p => p.metodo === 'POST' && p.ruta === '/api/admin/guias/apertura-historica').length === 1,
    'El navegador no envió una sola apertura');
  await comando('Page.reload');
  await esperar(() => evaluar("performance.getEntriesByType('navigation')[0]?.type === 'reload' && !!document.querySelector('app-guia-detalle .datos')"),
    'No se restauró el detalle histórico al recargar');
  await logout();
  console.log('CHROME_APERTURA_OK');
}
try {
  let puerto;
  await esperar(async () => { try { puerto = (await readFile(join(carpeta, 'DevToolsActivePort'), 'utf8')).trim().split(/\r?\n/); return puerto.length === 2; } catch { return false; } }, 'Chrome no inició depuración local');
  socket = new WebSocket('ws://127.0.0.1:' + puerto[0] + puerto[1]);
  await new Promise((r, reject) => { socket.addEventListener('open', r, { once: true }); socket.addEventListener('error', () => reject(new Error('No se pudo conectar a Chrome')), { once: true }); });
  socket.addEventListener('message', evento => {
    const mensaje = JSON.parse(evento.data);
    if (mensaje.id) {
      const p = pendientes.get(mensaje.id); pendientes.delete(mensaje.id);
      if (mensaje.error) p?.reject(new Error('Chrome rechazó una orden de comprobación')); else p?.resolve(mensaje.result);
    } else if (mensaje.method === 'Network.requestWillBeSent' && mensaje.params.request.url.startsWith(origen + '/api/')) {
      const req = mensaje.params.request;
      const url = new URL(req.url);
      peticiones.push({ ruta: url.pathname, desde: url.searchParams.get('desde'), hasta: url.searchParams.get('hasta'),
        metodo: req.method, basic: Object.keys(req.headers).some(h => h.toLowerCase() === 'authorization') });
    }
  });
  socket.addEventListener('close', () => { for (const p of pendientes.values()) p.reject(new Error('Chrome terminó la conexión')); pendientes.clear(); });
  const privado = await comando('Target.createBrowserContext', { disposeOnDetach: true }, true);
  const target = await comando('Target.createTarget', { url: 'about:blank', browserContextId: privado.browserContextId }, true);
  sesion = (await comando('Target.attachToTarget', { targetId: target.targetId, flatten: true }, true)).sessionId;
  await comando('Page.enable'); await comando('Runtime.enable'); await comando('Network.enable');
  await comando('Page.bringToFront');
  await comando('Page.navigate', { url: origen + '/app' });
  if (aperturaHistorica) {
    await probarApertura();
  } else {
  await login('admin.auth');
  assert(await evaluar("localStorage.length === 0 && sessionStorage.length === 0"), 'Almacenamiento del navegador contiene datos');
  assert(await evaluar("!document.cookie.split(';').some(c => /^(JSESSIONID|XSRF-TOKEN)=/.test(c.trim()))"), 'Cookie protegida accesible desde JavaScript');
  const cookies = (await comando('Network.getCookies', { urls: [origen] })).cookies;
  const cookie = cookies.find(c => c.name === 'JSESSIONID');
  assert(cookie?.httpOnly && !cookie.secure && cookie.sameSite === 'Lax', 'Atributos de sesión local incorrectos');
  const antesRecargar = performance.now(); await comando('Page.reload');
  await esperar(async () => await evaluar("performance.getEntriesByType('navigation')[0]?.type === 'reload'") && await panelListo(), 'No se restauró la identidad al recargar');
  resultados.push({ paso: 'recarga', total_observado_ms: Math.round(performance.now() - antesRecargar) });
  assert(peticiones.filter(p => p.ruta === '/api/auth/login').length === 1, 'Recargar repitió login');
  const ranking = () => evaluar("document.querySelector('.ranking .clientes-deudores')?.innerText");
  const rankingInicial = await ranking();
  assert(rankingInicial, 'No se mostró el ranking de deudores tras recargar');
  const hoy = new Intl.DateTimeFormat('sv-SE', { dateStyle: 'short', timeZone: 'America/Lima' }).format(new Date());
  const mover = dias => {
    const fecha = new Date(`${hoy}T12:00:00Z`);
    fecha.setUTCDate(fecha.getUTCDate() + dias);
    return fecha.toISOString().slice(0, 10);
  };
  const aPantalla = fecha => fecha.split('-').reverse().join('/');
  const primerDia = `${hoy.slice(0, 7)}-01`;
  let rangoAnterior = `${primerDia}/${hoy}`;
  for (const [nombre, desde, hasta] of [
    ['Hoy', hoy, hoy], ['Ayer', mover(-1), mover(-1)], ['7 días', mover(-6), hoy], ['Este mes', primerDia, hoy],
  ]) {
    const antes = peticiones.length; const inicio = performance.now();
    const rango = `${desde}/${hasta}`;
    const solicitudesEsperadas = Number(rango !== rangoAnterior);
    await evaluar("[...document.querySelectorAll('.periodos button')].find(b => b.textContent.trim() === " + JSON.stringify(nombre) + ').click()');
    const periodoVisible = `${aPantalla(desde)} al ${aPantalla(hasta)}`;
    await esperar(async () => await panelListo() && await evaluar("document.querySelector('.periodo')?.textContent.trim().endsWith(" + JSON.stringify(periodoVisible) + ')'),
      'No se mostró el resumen del período ' + nombre);
    const consultas = peticiones.slice(antes).filter(p => p.ruta.startsWith('/api/admin/reportes/'));
    assert(!consultas.some(p => p.ruta === '/api/admin/reportes/deudores') && await ranking() === rankingInicial,
      'Cambiar a ' + nombre + ' no conservó el ranking vigente de deudores');
    assert(consultas.length === solicitudesEsperadas && consultas.every(p =>
      p.metodo === 'GET' && p.ruta === '/api/admin/reportes/resumen' && p.desde === desde && p.hasta === hasta),
      'Solicitudes de resumen inesperadas para ' + nombre);
    resultados.push({ paso: nombre, total_observado_ms: Math.round(performance.now() - inicio), solicitudes: consultas.length });
    rangoAnterior = rango;
  }
  await comando('Emulation.setDeviceMetricsOverride', { width: 375, height: 812, deviceScaleFactor: 1, mobile: true });
  await esperar(() => evaluar("innerWidth === 375 && document.querySelector('.menu').getClientRects().length > 0"), 'No se estabilizó el viewport móvil');
  await evaluar('window.scrollTo(0, 0)');
  const posicion = await evaluar("document.querySelector('main').getBoundingClientRect().top");
  await evaluar("document.querySelector('.menu').focus()");
  assert(await evaluar("document.activeElement.classList.contains('menu')"), 'El botón Menú no obtuvo foco');
  await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13, text: '\r', unmodifiedText: '\r' });
  await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
  assert(await evaluar("document.querySelector('dialog').open"), 'El teclado no abrió el menú móvil');
  assert(await evaluar("Math.abs(document.querySelector('main').getBoundingClientRect().top - " + posicion + ') < 1'), 'El menú desplazó el contenido');
  await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
  await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
  await esperar(() => evaluar("!document.querySelector('dialog').open && document.activeElement.classList.contains('menu')"), 'Escape no cerró el menú y devolvió el foco');
  await comando('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false });
  const segunda = await comando('Target.createTarget', { url: origen + '/app', browserContextId: privado.browserContextId }, true);
  const sesionSegunda = (await comando('Target.attachToTarget', { targetId: segunda.targetId, flatten: true }, true)).sessionId;
  await esperar(async () => (await comando('Runtime.evaluate', { expression: "document.querySelectorAll('.tarjetas article').length === 4", returnByValue: true }, false, sesionSegunda)).result.value, 'La segunda pestaña no restauró la identidad');
  await comando('Page.bringToFront');
  await logout();
  await esperar(async () => (await comando('Runtime.evaluate', { expression: "document.querySelectorAll('.tarjetas article').length === 0", returnByValue: true }, false, sesionSegunda)).result.value, 'Otra pestaña conservó datos financieros tras logout');
  await comando('Target.closeTarget', { targetId: segunda.targetId }, true);
  const replay = await fetch(origen + '/api/auth/me', { headers: { Cookie: 'JSESSIONID=' + cookie.value } });
  assert(replay.status === 401, 'Una cookie cerrada pudo reutilizarse');
  await login('admin.auth'); await logout();
  await login('lector.auth');
  const rutasLector = await evaluar("[...document.querySelectorAll('.lateral nav a')].map(a => a.getAttribute('href'))");
  assert(JSON.stringify(rutasLector) === JSON.stringify(['/app', '/app/clientes', '/app/guias', '/app/cobranzas', '/app/reportes']), 'Navegación LECTOR incorrecta');
  await evaluar("document.querySelector('.lateral nav a[href=\"/app/clientes\"]').click()");
  await esperar(() => evaluar("location.pathname === '/app/clientes' && !!document.querySelector('app-clientes')"), 'LECTOR no pudo navegar a Clientes');
  assert(await evaluar("!document.querySelector('a[href=\"/app/clientes/nuevo\"]')"), 'LECTOR tiene acceso visible al alta de clientes');
  await logout();
  const antesVendedor = reportes(); await login('seller.auth', false);
  assert(reportes() === antesVendedor, 'VENDEDOR solicitó reportes administrativos');
  await logout();
  assert(peticiones.every(p => !p.basic), 'Se envió Authorization desde Angular');
  assert(await evaluar("localStorage.length === 0 && sessionStorage.length === 0"), 'Logout dejó almacenamiento persistente');
  console.log('CHROME_SESION_OK ' + JSON.stringify({ comprobaciones: ['login', 'recarga', 'roles', 'csrf', 'cookie-httponly', 'sin-storage', 'periodos', 'movil-teclado', 'logout', 'otra-pestana', 'replay-rechazado', 'nuevo-login'], resultados }));
  }
} finally {
  if (socket?.readyState === WebSocket.OPEN) { try { await comando('Browser.close', {}, true); } catch {} socket.close(); }
  proceso.kill(); servidor.closeAllConnections(); await new Promise(r => servidor.close(r));
}
