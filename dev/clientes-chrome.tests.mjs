// Ensayo visual de Clientes con Chrome y respuestas HTTP simuladas.
// Requiere Angular en localhost:4200. Intercepta TODA /api/: no toca el backend ni SQL.
import { spawn } from 'node:child_process';
import { mkdir, readFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
import { simulacionFinanciera } from './guias-financieras-chrome.mjs';
import { simulacionRegistroCobranza, ensayarRegistroCobranza } from './cobranzas-registro-chrome.mjs';
import { simulacionCredito } from './credito-chrome.mjs';
import { simulacionReversion } from './reversion-chrome.mjs';
import { simulacionDeudas } from './deudas-chrome.mjs';
import { simulacionIngresos } from './ingresos-chrome.mjs';
import { simulacionMovimientos } from './movimientos-chrome.mjs';
import { simulacionBodySecret } from './body-secret-chrome.mjs';
import { simulacionClientesVisual } from './clientes-visual-chrome.mjs';
import { simulacionFichaVisual } from './ficha-visual-chrome.mjs';
import { capturarGuiasVisual } from './guias-visual-chrome.mjs';
import { capturarCobranzasVisual, simulacionCobranzasVisual } from './cobranzas-visual-chrome.mjs';
import { capturarReportesVisual } from './reportes-visual-chrome.mjs';
const capturarReporte=process.argv.includes('--capturar-reportes')?capturarReportesVisual:undefined;
const probarCobranzasVisual=process.argv.includes('--visual-cobranzas');
const cobranzasVisual=simulacionCobranzasVisual();
const capturarCobranza=process.argv.includes('--capturar-cobranzas')?capturarCobranzasVisual:undefined;
const visualGuias = process.argv.includes('--visual-guias');
async function capturarGuia(etapa) { if (visualGuias) await capturarGuiasVisual({ comando, evaluar, assert }, etapa); }
const probarFichaVisual=process.argv.includes('--visual-ficha');
const fichaVisual=simulacionFichaVisual();
const probarClientesVisual=process.argv.includes('--visual-clientes');
const clientesVisuales=simulacionClientesVisual();
const probarBodySecret=process.argv.includes('--body-secret');
const bodySecretSimulado=simulacionBodySecret();
const probarMovimientos=process.argv.includes('--movimientos');
const movimientosSimulados=simulacionMovimientos();
const probarIngresos=process.argv.includes('--ingresos');
const ingresosSimulados=simulacionIngresos();
const probarDeudas=process.argv.includes('--deudas');
const deudasSimuladas=simulacionDeudas();
const reversionPagos=process.argv.includes('--reversion-pagos');
const reversionSimulada=simulacionReversion();
const creditoExistente=process.argv.includes('--credito-existente');
const creditoSimulado=simulacionCredito();

const gestion = process.argv.includes('--gestion');
const probarCobranzas = process.argv.includes('--cobranzas');
const registroCobranzas = process.argv.includes('--registro-cobranzas');
const cobros = simulacionRegistroCobranza();
const registroGuias = process.argv.includes('--registro-guias');
const correccionGuias = process.argv.includes('--correccion-guias');
const finanzasGuias = process.argv.includes('--finanzas-guias');
const finanzas = simulacionFinanciera();
const probarDetalle = process.argv.includes('--detalle-guias');
const probarGuias = process.argv.includes('--guias') || probarDetalle;
if ([gestion, probarGuias, registroGuias, correccionGuias, finanzasGuias, probarCobranzas, registroCobranzas, creditoExistente, reversionPagos, probarDeudas, probarIngresos, probarMovimientos, probarBodySecret].filter(Boolean).length > 1) throw new Error('Ejecutar los modos por separado.');
let rolCorreccion = 'ADMINISTRADOR', rechazoCorreccion = 0;
let guiaCorreccion = { id: 9002, clienteId: 1, vendedorId: 1, numeroGuia: '008831', cantidadDocenas: 2, fechaEntrega: '2026-01-02', observaciones: 'Texto anterior', version: 7, origen: 'NUEVA', importeInicial: 100, saldoInicial: 100, importeVigente: 100, saldoPendiente: 100, estado: 'VIGENTE', operacionAnulacionId: null, fechaAnulacion: null };
const intentosCorreccion = [];
const guiasCreadas = new Map();
const intentosRegistro = [];
const guiasSimuladas = [1,2,3,4,5,6,6,6].map((clienteId, i) => ({ id: 101+i, clienteId, numeroGuia: String(970001+i), fechaEntrega: '2026-11-25', importeVigente: [100,200,150,300,120,40,60,80][i], saldoPendiente: [100,120,0,0,0,40,60,80][i], estado: 'VIGENTE' }));
const guiaConCeros = { ...guiasSimuladas[0], id: 11, numeroGuia: '000012' };
function cobranzasDetalle(clienteId) {
  const importes = { 1: [], 2: [80], 3: [150], 4: [100, 200], 5: [170], 6: [] }[clienteId] ?? [];
  const g = guiasSimuladas.find(g => g.clienteId === clienteId);
  return importes.map((monto, i) => ({ cobranzaId: clienteId * 10 + i, cliente: { id: clienteId, nombre: 'Cliente simulado ' + clienteId }, responsable: { id: 1, nombre: 'Responsable de cobranza simulado' }, registradoEn: '2026-11-26T02:00:00Z',
    pago: { pagoId: clienteId * 10 + i, codigoPago: 'PAGO-SIMULADO-' + clienteId + '-' + i, monto, metodoPago: clienteId === 5 ? 'TRANSFERENCIA_BCP' : clienteId === 3 || i === 1 ? 'YAPE' : 'EFECTIVO', fechaPago: '2026-11-25', estado: 'VIGENTE', reversion: null,
      aplicaciones: [{ aplicacionId: clienteId * 10 + i, guiaId: g.id, numeroGuia: g.numeroGuia, importeAplicado: clienteId === 5 ? 120 : monto, importeNeto: clienteId === 5 ? 120 : monto, fechaAplicacion: '2026-11-25', registradoEn: '2026-11-26T02:00:00Z', actorId: 1, operacionId: clienteId * 10 + i, origen: 'INICIAL', tipoOperacion: 'REGISTRAR_COBRANZA', compensaciones: [] }] } }));
}
const clientes = new Map(Array.from({ length: 6 }, (_, i) => [i + 1, { id: i + 1, nombre: 'Cliente simulado ' + (i + 1), documento: i === 0 ? '00123456' : null, activo: i !== 5, telefono: '999000111', direccion: 'Dirección simulada', creadoEn: '2026-11-25T18:00:00Z', actualizadoEn: null, version: 0 }]));
const recibos = new Map();
let tokenActual = '', tokensEmitidos = 0, escrituras = 0;
const perfil = resolve('.local/clientes-chrome-' + Date.now());
await mkdir(perfil, { recursive: true });
const chrome = spawn('C:/Program Files/Google/Chrome/Application/chrome.exe', [
  '--headless=new', '--disable-gpu', '--disable-background-networking', '--no-first-run',
  '--remote-debugging-port=0', '--remote-debugging-address=127.0.0.1', '--user-data-dir=' + perfil,
  'about:blank',
], { windowsHide: true, stdio: 'ignore' });
const pausa = ms => new Promise(r => setTimeout(r, ms));
const assert = (ok, mensaje) => { if (!ok) throw new Error(mensaje); };
async function esperar(condicion) {
  const inicio = Date.now();
  while (Date.now() - inicio < 20000) {
    if (await condicion()) return;
    await pausa(50);
  }
  const estado = await evaluar("({ruta:location.pathname,menu:document.querySelector('.menu')?.getAttribute('aria-expanded'),dialogo:document.querySelector('dialog')?.open,enlacesMenu:document.querySelectorAll('dialog a').length,overlay:!!document.querySelector('vite-error-overlay')})");
  throw new Error('No se completó la comprobación de Chrome: ' + JSON.stringify(estado));
}
let socket, sesion, contador = 0;
const pendientes = new Map(), peticiones = [], fallos = [];
function comando(method, params = {}, global = false) {
  return new Promise((resolve, reject) => {
    const id = ++contador;
    pendientes.set(id, { resolve, reject });
    socket.send(JSON.stringify({ id, method, params, ...(!global && sesion ? { sessionId: sesion } : {}) }));
  });
}
async function evaluar(expression) {
  const r = await comando('Runtime.evaluate', { expression, returnByValue: true });
  if (r.exceptionDetails) throw new Error('Falló una comprobación del DOM');
  return r.result.value;
}
try {
  let puerto;
  await esperar(async () => {
    try { puerto = (await readFile(join(perfil, 'DevToolsActivePort'), 'utf8')).trim().split(/\r?\n/); return puerto.length === 2; }
    catch { return false; }
  });
  socket = new WebSocket('ws://127.0.0.1:' + puerto[0] + puerto[1]);
  await new Promise((r, reject) => { socket.addEventListener('open', r, { once: true }); socket.addEventListener('error', reject, { once: true }); });
  socket.addEventListener('message', evento => {
    const mensaje = JSON.parse(evento.data);
    if (mensaje.id) {
      const p = pendientes.get(mensaje.id); pendientes.delete(mensaje.id);
      if (mensaje.error) p?.reject(new Error('Chrome rechazó una orden')); else p?.resolve(mensaje.result);
    } else if (mensaje.method === 'Fetch.requestPaused') {
      const { requestId, request } = mensaje.params, url = new URL(request.url);
      if(probarFichaVisual){const r=fichaVisual.responder(request,url);void comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción Ficha visual falló'));return;}
      if(probarClientesVisual){const r=clientesVisuales.responder(request,url);void(async()=>{if(r.demoraMs)await pausa(r.demoraMs);await comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')});})().catch(()=>fallos.push('Intercepción Clientes visual falló'));return;}
      if(probarCobranzasVisual){const r=cobranzasVisual.responder(request,url);void comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción Cobranzas visual falló'));return;}
      if(probarBodySecret){const r=bodySecretSimulado.responder(request,url);void comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción Body Secret falló'));return;}
      if(probarMovimientos){const r=movimientosSimulados.responder(request,url);void comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción movimientos falló'));return;}
      if(probarIngresos){const r=ingresosSimulados.responder(request,url);void comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:r.headers??[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción ingresos falló'));return;}
      if(probarDeudas){const r=deudasSimuladas.responder(request,url);void comando('Fetch.fulfillRequest',{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción deudas falló'));return;}
      if(reversionPagos){const r=reversionSimulada.responder(request,url);void comando(r.perderRespuesta?'Fetch.failRequest':'Fetch.fulfillRequest',r.perderRespuesta?{requestId,errorReason:'TimedOut'}:{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción reversión falló'));return;}
      if(creditoExistente){const r=creditoSimulado.responder(request,url);void comando(r.perderRespuesta?'Fetch.failRequest':'Fetch.fulfillRequest',r.perderRespuesta?{requestId,errorReason:'TimedOut'}:{requestId,responseCode:r.status,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(r.body).toString('base64')}).catch(()=>fallos.push('Intercepción crédito falló'));return;}
      if (registroCobranzas) {
        const respuesta = cobros.responder(request, url);
        if (respuesta.perderRespuesta) void comando('Fetch.failRequest', { requestId, errorReason: 'TimedOut' }).catch(() => fallos.push('Timeout de cobranza falló'));
        else void comando('Fetch.fulfillRequest', { requestId, responseCode: respuesta.status, responseHeaders: [{ name: 'Content-Type', value: 'application/json' }], body: Buffer.from(respuesta.body).toString('base64') }).catch(() => fallos.push('Intercepción de cobranza falló'));
        return;
      }
      if (finanzasGuias) {
        const respuesta = finanzas.responder(request, url);
        if (respuesta.perderRespuesta) void comando('Fetch.failRequest', { requestId, errorReason: 'TimedOut' }).catch(() => fallos.push('Timeout financiero falló'));
        else void comando('Fetch.fulfillRequest', { requestId, responseCode: respuesta.status, responseHeaders: [{ name: 'Content-Type', value: 'application/json' }], body: Buffer.from(respuesta.body).toString('base64') }).catch(() => fallos.push('Intercepción financiera falló'));
        return;
      }
      peticiones.push(url.pathname + url.search);
      let status = 200, datos;
      if (request.method !== 'GET') {
        const cabecera = nombre => Object.entries(request.headers).find(([k]) => k.toLowerCase() === nombre.toLowerCase())?.[1];
        const rutaPermitida = request.method === 'POST' && url.pathname === '/api/clientes' || request.method === 'PUT' && /^\/api\/clientes\/\d+$/.test(url.pathname) || request.method === 'PATCH' && /^\/api\/clientes\/\d+\/estado$/.test(url.pathname);
        const clave = cabecera('Idempotency-Key');
        if (correccionGuias && request.method === 'PATCH' && url.pathname === '/api/guias/9002') {
          intentosCorreccion.push({ clave, cuerpo: request.postData, token: cabecera('X-XSRF-TOKEN') });
          const cuerpo = JSON.parse(request.postData);
          if (!clave || cabecera('X-XSRF-TOKEN') !== tokenActual || cabecera('Authorization')) { status = 403; datos = { codigo: 'CSRF_INVALIDO' }; fallos.push('Protección de corrección ausente'); }
          else if (rechazoCorreccion) { status = rechazoCorreccion; datos = status === 403 ? { codigo: 'CSRF_INVALIDO' } : {}; }
          else if (rolCorreccion === 'LECTOR' || (rolCorreccion === 'VENDEDOR' && guiaCorreccion.vendedorId !== 1)) { status = 403; datos = {}; fallos.push('Escritura de perfil no autorizado'); }
          else if (Object.keys(cuerpo).some(k => !['version', 'motivo', 'cantidadDocenas', 'fechaEntrega', 'observaciones'].includes(k))) { status = 400; datos = {}; fallos.push('Campo fuera de corrección básica'); }
          else if (recibos.has(clave)) {
            if (intentosCorreccion.find(i => i.clave === clave).cuerpo !== request.postData) { status = 409; datos = {}; fallos.push('Replay cambió cuerpo'); }
            else datos = recibos.get(clave);
          }
          else if (cuerpo.version !== guiaCorreccion.version) { status = 409; datos = {}; }
          else {
            const { version, motivo, ...cambios } = cuerpo;
            guiaCorreccion = { ...guiaCorreccion, ...cambios, version: version + 1 };
            escrituras++; datos = { version: 1, operacionId: 1900 + escrituras, guia: { ...guiaCorreccion } }; recibos.set(clave, datos);
            if (escrituras === 1) { void comando('Fetch.failRequest', { requestId, errorReason: 'TimedOut' }).catch(() => fallos.push('Timeout simulado falló')); return; }
          }
        }
        else if (correccionGuias && request.method === 'POST' && url.pathname === '/api/auth/logout') { status = 204; datos = null; }
        else if (registroGuias && request.method === 'POST' && url.pathname === '/api/guias') {
          intentosRegistro.push({ clave, cuerpo: request.postData });
          if (!clave || cabecera('X-XSRF-TOKEN') !== tokenActual || tokensEmitidos < 2 || cabecera('Authorization')) { status = 403; datos = { codigo: 'CSRF_INVALIDO' }; fallos.push('Protección de registro ausente'); }
          else if (recibos.has(clave)) {
            if (intentosRegistro[0].cuerpo !== request.postData) { status = 409; datos = {}; fallos.push('Reintento con contenido diferente'); }
            else { status = 201; datos = recibos.get(clave); }
          } else {
            const cuerpo = JSON.parse(request.postData);
            if (guiasCreadas.has(cuerpo.numeroGuia) || guiasSimuladas.some(g => g.numeroGuia === cuerpo.numeroGuia)) { status = 409; datos = {}; }
            else if (!clientes.get(cuerpo.clienteId)?.activo || !/^[0-9]{6}$/.test(cuerpo.numeroGuia) || !Number.isInteger(cuerpo.cantidadDocenas) || cuerpo.vendedorId !== undefined) { status = 400; datos = {}; fallos.push('Cuerpo de registro inesperado'); }
            else {
              const g = { id: 9001, clienteId: cuerpo.clienteId, numeroGuia: cuerpo.numeroGuia, fechaEntrega: cuerpo.fechaEntrega, cantidadDocenas: cuerpo.cantidadDocenas, observaciones: cuerpo.observaciones, vendedorId: 1, importeInicial: cuerpo.importeTotal, importeVigente: cuerpo.importeTotal, saldoInicial: cuerpo.importeTotal, saldoPendiente: cuerpo.importeTotal, origen: 'NUEVA', version: 0, estado: 'VIGENTE', operacionAnulacionId: null, fechaAnulacion: null };
              guiasCreadas.set(g.numeroGuia, g); escrituras++; recibos.set(clave, { version: 1, operacionId: 900, guia: g });
              // Simular persistencia y pérdida de respuesta. Nunca se envía al backend real.
              void comando('Fetch.failRequest', { requestId, errorReason: 'TimedOut' }).catch(() => fallos.push('Simulación de timeout fallida')); return;
            }
          }
        }
        else if (!gestion || !rutaPermitida) { status = 405; datos = {}; fallos.push('Escritura no autorizada en simulación'); }
        else if (!clave || cabecera('X-XSRF-TOKEN') !== tokenActual || tokensEmitidos < 2) { status = 403; datos = { codigo: 'CSRF_INVALIDO' }; fallos.push('CSRF o idempotencia ausente'); }
        else if (recibos.has(clave)) datos = recibos.get(clave);
        else {
          const cuerpo = JSON.parse(request.postData), id = request.method === 'POST' ? 100 : Number(url.pathname.split('/')[3]);
          const previo = clientes.get(id);
          if (request.method !== 'POST' && cuerpo.version !== previo?.version) { status = 409; datos = {}; }
          else {
            const actualizado = request.method === 'POST' ? { ...cuerpo, id, activo: true, version: 0, creadoEn: '2026-11-26T18:00:00Z', actualizadoEn: null } :
              request.method === 'PUT' ? { ...previo, nombre: cuerpo.nombre, documento: cuerpo.documento, telefono: cuerpo.telefono, direccion: cuerpo.direccion, version: previo.version + 1 } :
              { ...previo, activo: cuerpo.activo, version: previo.version + 1 };
            clientes.set(id, actualizado); escrituras++; datos = { contrato: 1, operacionId: 1000 + escrituras, cliente: actualizado }; recibos.set(clave, datos);
            if (request.method === 'POST') status = 201;
          }
        }
      }
      else if (url.pathname === '/api/auth/me') datos = { id: 1, nombre: 'Usuario de prueba', username: 'fixture', rol: correccionGuias ? rolCorreccion : registroGuias ? 'VENDEDOR' : gestion ? 'ADMINISTRADOR' : 'LECTOR', activo: true };
      else if (url.pathname === '/api/auth/csrf') { tokenActual = 'solo-fixture-' + (++tokensEmitidos); datos = { headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: tokenActual }; }
      else if (correccionGuias && url.pathname === '/api/guias/9002') datos = guiaCorreccion;
      else if (correccionGuias && url.pathname === '/api/admin/clientes/1/movimientos-guias') datos = { clienteId: 1, filtros: { guiaId: 9002 }, zonaNegocio: 'America/Lima', movimientos: { contenido: [], page: 0, size: 20, hasNext: false } };
      else if (url.pathname === '/api/guias' && (probarGuias || registroGuias)) {
        const numero = url.searchParams.get('numero');
        datos = guiasCreadas.get(numero) ?? (numero === '000012' ? guiaConCeros : guiasSimuladas.find(g => g.numeroGuia === numero));
        if (!datos) { status = 404; datos = {}; }
      }
      else if (/^\/api\/guias\/\d+$/.test(url.pathname) && (probarDetalle || registroGuias)) {
        const id = Number(url.pathname.split('/')[3]); const g = [...guiasCreadas.values()].find(g => g.id === id) ?? (id === 11 ? guiaConCeros : guiasSimuladas.find(g => g.id === id));
        if (!g) { status = 404; datos = {}; }
        else datos = { ...g, vendedorId: 1, cantidadDocenas: 1, observaciones: g.observaciones ?? null, origen: registroGuias ? 'NUEVA' : 'OPERATIVA', importeInicial: g.importeVigente, saldoInicial: g.importeVigente, version: 0, operacionAnulacionId: null, fechaAnulacion: null };
      }
      else if (/^\/api\/admin\/clientes\/\d+\/movimientos-guias$/.test(url.pathname) && probarDetalle) {
        const clienteId = Number(url.pathname.split('/')[4]); const guiaId = Number(url.searchParams.get('guiaId'));
        const g = guiaId === 11 ? guiaConCeros : guiasSimuladas.find(g => g.id === guiaId);
        if (!g || g.clienteId !== clienteId) { status = 400; datos = {}; fallos.push('Filtro de historial incorrecto'); }
        else datos = { clienteId, filtros: { guiaId }, zonaNegocio: 'America/Lima', consultadoEn: '2026-11-26T02:00:00Z', movimientos: { contenido: [{ ajusteId: guiaId, tipo: 'INICIAL', guiaId, numeroGuia: g.numeroGuia, monto: g.importeVigente, variacionObligacion: g.importeVigente, fechaEfectiva: '2026-11-25', operacionId: guiaId, tipoOperacion: 'REGISTRAR_GUIA', secuencia: 1, actor: { id: 1, nombre: 'Actor de ajuste simulado' }, registradoEn: '2026-11-26T02:00:00Z', motivo: null }], page: Number(url.searchParams.get('page')), size: 20, totalElementos: 1, totalPaginas: 1, hasNext: false } };
      }
      else if (url.pathname === '/api/clientes') datos = [...clientes.values()].filter(c => !url.searchParams.get('nombre') || c.nombre.toLowerCase().includes(url.searchParams.get('nombre').toLowerCase()));
      else if (/^\/api\/clientes\/\d+(\/estado-cuenta|\/guias|\/cobranzas|\/credito|\/credito\/movimientos)?$/.test(url.pathname)) {
        const id = Number(url.pathname.split('/')[3]);
        const pagina = { content: [], page: Number(url.searchParams.get('page') ?? 0), size: 20, hasNext: false };
        if (url.pathname.endsWith('/estado-cuenta')) datos = { cliente: { id, nombre: clientes.get(id).nombre }, deudaPendienteTotal: id < 100 ? 100 : 0, creditoDisponible: id < 100 ? 50 : 0, cantidadGuiasPendientes: id < 100 ? 1 : 0, importeVigenteTotal: id < 100 ? 180 : 0, totalAplicado: id < 100 ? 80 : 0, ultimoPago: null };
        else if (url.pathname.endsWith('/guias')) datos = { ...pagina, content: probarGuias ? guiasSimuladas.filter(g => g.clienteId === id) : id < 100 ? [{ id: 11, clienteId: id, numeroGuia: '000012', fechaEntrega: '2026-11-25', importeVigente: 180, saldoPendiente: 100, estado: 'VIGENTE' }] : [] };
        else if (url.pathname.endsWith('/cobranzas')) datos = { ...pagina, content: registroGuias ? [] : probarDetalle || probarCobranzas ? cobranzasDetalle(id) : [{ cobranzaId: 8, cliente: { id }, responsable: { nombre: 'Prueba' }, pago: { pagoId: 9, codigoPago: 'PAGO-SIMULADO', monto: 80, metodoPago: 'YAPE', fechaPago: '2026-11-25', estado: 'VIGENTE', reversion: null, aplicaciones: [] } }] };
        else if (url.pathname.endsWith('/credito/movimientos')) datos = { ...pagina, clienteId: id };
        else if (url.pathname.endsWith('/credito')) datos = { ...pagina, clienteId: id, creditoDisponibleTotal: registroGuias || (probarDetalle && id !== 5) ? 0 : 50, content: probarDetalle || registroGuias ? [] : [{ pagoId: 10, codigoPago: 'CREDITO-SIMULADO', fechaPago: '2026-11-25', montoOriginal: 150, aplicadoNeto: 100, disponible: 50 }] };
        else datos = clientes.get(id);
      }
      else { status = 404; datos = {}; fallos.push('Ruta API inesperada'); }
      void comando('Fetch.fulfillRequest', { requestId, responseCode: status, responseHeaders: [{ name: 'Content-Type', value: 'application/json' }], body: Buffer.from(JSON.stringify(datos)).toString('base64') }).catch(() => fallos.push('Intercepción fallida'));
    }
  });
  socket.addEventListener('close', () => {
    for (const p of pendientes.values()) p.reject(new Error('Chrome cerró la conexión de prueba'));
    pendientes.clear();
  });
  const target = await comando('Target.createTarget', { url: 'about:blank' }, true);
  sesion = (await comando('Target.attachToTarget', { targetId: target.targetId, flatten: true }, true)).sessionId;
  await comando('Page.enable'); await comando('Runtime.enable');
  await comando('Fetch.enable', { patterns: [{ urlPattern: '*/api/*', requestStage: 'Request' }] });
  await comando('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false });
  if (probarFichaVisual) {
    await fichaVisual.ejecutar({comando,evaluar,esperar,assert});
  } else if (probarClientesVisual) {
    await clientesVisuales.ejecutar({comando,evaluar,esperar,assert});
  } else if (probarCobranzasVisual) {
    await cobranzasVisual.ejecutar({comando,evaluar,esperar,assert});
  } else if (probarBodySecret) {
    await bodySecretSimulado.ejecutar({comando,evaluar,esperar,assert,capturar:capturarReporte});
  } else if (probarMovimientos) {
    await movimientosSimulados.ejecutar({comando,evaluar,esperar,assert,capturar:capturarReporte});
  } else if (probarIngresos) {
    await ingresosSimulados.ejecutar({comando,evaluar,esperar,assert,capturar:capturarReporte});
  } else if (probarDeudas) {
    await deudasSimuladas.ejecutar({comando,evaluar,esperar,assert,capturar:capturarReporte});
  } else if (reversionPagos) {
    await reversionSimulada.ejecutar({comando,evaluar,esperar,assert});
  } else if (creditoExistente) {
    await creditoSimulado.ejecutar({comando,evaluar,esperar,assert,capturar:capturarCobranza});
  } else if (registroCobranzas) {
    await ensayarRegistroCobranza({ comando, evaluar, esperar, assert, sim: cobros, capturar:capturarCobranza });
  } else if (probarCobranzas) {
    await comando('Page.navigate', { url: 'http://localhost:4200/app/cobranzas' });
    await esperar(() => evaluar("!!document.querySelector('#cobranza-cliente')"));
    assert(peticiones.every(p => p.startsWith('/api/auth/')), 'Consulta sin seleccionar cliente');
    await evaluar("{const e=document.querySelector('#cobranza-cliente');e.value='Cliente';e.dispatchEvent(new Event('input'));document.querySelector('app-cobranzas form').requestSubmit();}");
    await esperar(() => evaluar("document.querySelectorAll('app-cobranzas .clientes button').length===6"));
    for (const [indice, importes] of [[1,['80.00']],[2,['150.00']],[3,['100.00','200.00']],[4,['170.00']]]) {
      const antes = peticiones.length;
      await evaluar(`document.querySelectorAll('app-cobranzas .clientes button')[${indice}].click()`);
      await esperar(() => evaluar(`document.querySelectorAll('app-cobranzas .pago').length===${importes.length}`));
      const recibidos = await evaluar("[...document.querySelectorAll('app-cobranzas .pago .importe')].map(e=>e.textContent.trim())");
      assert(importes.every((v,i)=>recibidos[i].includes(v)), 'Importes originales incorrectos');
      assert(peticiones.length === antes+1, 'N+1 o consultas duplicadas');
      for (const width of [1280,375,320]) {
        await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width<760 });
        assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'), 'Cobranzas desborda');
      }
    }
    assert(await evaluar("document.querySelectorAll('app-cobranzas .pago').length===1 && !document.querySelector('app-cobranzas .pago .importe').textContent.includes('50.00')"), 'Crédito E duplicó ingreso');
    await evaluar("document.querySelector('.menu').click()"); await esperar(() => evaluar("document.querySelector('dialog')?.open"));
    await comando('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27}); await comando('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    await esperar(() => evaluar("!document.querySelector('dialog').open && document.activeElement===document.querySelector('.menu')"));
    await evaluar("[...document.querySelectorAll('app-cobranzas button')].find(b=>b.textContent.trim()==='Limpiar').click()");
    await esperar(() => evaluar("document.querySelectorAll('app-cobranzas .pago').length===0"));
    assert(escrituras===0 && !peticiones.some(p=>p.startsWith('/api/admin/')), 'Escritura o reporte administrativo');
    assert(await evaluar('localStorage.length===0 && sessionStorage.length===0'), 'Persistencia financiera');
    console.log(JSON.stringify({resultado:'OK',cobranzas:true,transporte:'HTTP simulado, sin backend ni SQL',pagos:[80,150,100,200,170],viewports:[1280,375,320],escrituras:0}));
  } else if (finanzasGuias) {
    await finanzas.ejecutar({ comando, evaluar, esperar, assert });
  } else if (correccionGuias) {
    const detalleListo = () => evaluar("!!document.querySelector('a[href=\"/app/guias/9002/corregir\"]')");
    const formularioListo = () => evaluar("document.querySelector('#correccion-docenas')?.value !== undefined");
    const recargarCorreccion = async () => {
      // Page.reload responde antes de destruir el DOM anterior. Esperar el documento nuevo.
      await evaluar('window.__recargaEnsayo=true'); await comando('Page.reload');
      await esperar(() => evaluar("!window.__recargaEnsayo && !!document.querySelector('app-guia-detalle .identidad')"));
    };
    const rellenar = async (docenas = '3', observaciones = 'Texto corregido') => evaluar(`{
      for (const [id, valor] of [['correccion-docenas',${JSON.stringify(docenas)}],['correccion-observaciones',${JSON.stringify(observaciones)}],['correccion-motivo','Corrección Chrome simulada']]) {
        const e=document.getElementById(id); e.value=valor; e.dispatchEvent(new Event('input'));
      }
      const c=document.getElementById('correccion-confirmar'); if(!c.checked)c.click();
    }`);
    await comando('Page.navigate', { url: 'http://localhost:4200/app/guias/9002' }); await esperar(detalleListo);
    await evaluar("document.querySelector('a[href=\"/app/guias/9002/corregir\"]').click()"); await esperar(formularioListo);
    assert(await evaluar("document.querySelector('#correccion-docenas').value==='2' && document.querySelector('#correccion-fecha').value==='2026-01-02' && document.querySelector('#correccion-observaciones').value==='Texto anterior'"), 'Precarga incorrecta');
    for (const width of [1280, 375, 320]) {
      await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
      assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'Corrección desborda el viewport');
    }
    await evaluar("[...document.querySelectorAll('app-guia-correccion button')].find(b=>b.textContent.trim()==='Cancelar').click()"); await esperar(detalleListo);
    assert(intentosCorreccion.length === 0, 'Cancelar escribió');
    await evaluar("document.querySelector('a[href=\"/app/guias/9002/corregir\"]').click()"); await esperar(formularioListo); await rellenar();
    await evaluar("document.querySelector('app-guia-correccion form').requestSubmit();document.querySelector('app-guia-correccion form').requestSubmit()");
    await esperar(() => evaluar("document.querySelector('app-guia-correccion .error')?.textContent.includes('No se pudo confirmar')"));
    assert(intentosCorreccion.length === 1 && escrituras === 1, 'Doble envío o reintento automático');
    await evaluar("[...document.querySelectorAll('app-guia-correccion button')].find(b=>b.textContent.includes('Consultar guía actual')).click()");
    await esperar(() => evaluar("document.querySelectorAll('app-guia-correccion aside').length===2"));
    assert(intentosCorreccion.length === 1 && await evaluar("location.pathname.endsWith('/corregir') && document.querySelector('#correccion-docenas').value==='3'"), 'Consultar sobrescribió o reenvió');
    await evaluar("[...document.querySelectorAll('app-guia-correccion button')].find(b=>b.textContent.includes('Reintentar el mismo')).click()"); await esperar(detalleListo);
    assert(intentosCorreccion.length === 2 && escrituras === 1, 'Replay duplicó la corrección');
    assert(intentosCorreccion[0].clave === intentosCorreccion[1].clave && intentosCorreccion[0].cuerpo === intentosCorreccion[1].cuerpo && intentosCorreccion[0].token !== intentosCorreccion[1].token, 'Replay alteró intento o no renovó CSRF');
    assert(guiaCorreccion.version === 8 && JSON.parse(intentosCorreccion[0].cuerpo).fechaEntrega === undefined, 'Versión o ausencia incorrecta');
    rolCorreccion = 'VENDEDOR'; await recargarCorreccion(); await esperar(detalleListo);
    await evaluar("document.querySelector('a[href=\"/app/guias/9002/corregir\"]').click()"); await esperar(formularioListo); await rellenar('4', '');
    rechazoCorreccion = 409; await evaluar("document.querySelector('app-guia-correccion form').requestSubmit()");
    await esperar(() => evaluar("document.querySelector('app-guia-correccion .error')?.textContent.includes('antecedentes')"));
    assert(guiaCorreccion.version === 8 && JSON.parse(intentosCorreccion.at(-1).cuerpo).observaciones === null, 'Conflicto escribió o limpieza no usa null');
    rechazoCorreccion = 403; await evaluar("[...document.querySelectorAll('app-guia-correccion button')].find(b=>b.textContent.includes('Reintentar el mismo')).click()");
    await esperar(() => evaluar("document.querySelector('app-guia-correccion .error')?.textContent.includes('CSRF')"));
    rechazoCorreccion = 0; await evaluar("[...document.querySelectorAll('app-guia-correccion button')].find(b=>b.textContent.includes('Reintentar el mismo')).click()"); await esperar(detalleListo);
    assert(escrituras === 2 && guiaCorreccion.observaciones === null && guiaCorreccion.version === 9, 'Corrección posterior incorrecta');
    await evaluar("document.querySelector('.menu').click()"); await esperar(() => evaluar("document.querySelector('dialog')?.open"));
    await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 }); await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
    await esperar(() => evaluar("!!document.querySelector('dialog') && !document.querySelector('dialog').open && document.activeElement===document.querySelector('.menu')"));
    guiaCorreccion.vendedorId = 99; await recargarCorreccion();
    assert(!await detalleListo(), 'Vendedor ajeno recibió acción'); rolCorreccion = 'LECTOR'; await recargarCorreccion(); assert(!await detalleListo(), 'LECTOR recibió acción');
    rolCorreccion = 'ADMINISTRADOR'; await recargarCorreccion(); await esperar(detalleListo);
    await evaluar("document.querySelector('a[href=\"/app/guias/9002/corregir\"]').click()"); await esperar(formularioListo); await rellenar('5');
    await evaluar("document.querySelector('.menu').click()"); await esperar(() => evaluar("document.querySelector('dialog')?.open"));
    await evaluar("document.querySelector('dialog button.salir').click()"); await esperar(() => evaluar("location.pathname==='/login'"));
    assert(await evaluar('localStorage.length===0 && sessionStorage.length===0'), 'Se persistió el borrador');
    assert(fallos.length === 0, 'Fallos en HTTP simulado');
    console.log(JSON.stringify({ resultado: 'OK', transporte: 'HTTP simulado, sin backend ni SQL', correccion_guias: true, escrituras_simuladas: escrituras, intentos_patch: intentosCorreccion.length, viewports: [1280,375,320], comprobaciones: ['precarga','cancelar sin escribir','campos omitidos','limpiar observaciones null','doble envío','respuesta perdida','consulta sin reenviar','replay misma clave y cuerpo','CSRF renovado y rechazado','409 antecedentes','roles','GET posterior','menú móvil y foco','logout','sin almacenamiento'] }));
  } else if (registroGuias) {
    await comando('Page.navigate', { url: 'http://localhost:4200/app/guias' });
    await esperar(() => evaluar("!!document.querySelector('a[href=\"/app/guias/nueva\"]')"));
    await capturarGuia('guias-con-alta');
    await evaluar("document.querySelector('a[href=\"/app/guias/nueva\"]').click()");
    await esperar(() => evaluar("!!document.querySelector('#registro-numero')"));
    assert(await evaluar("document.querySelector('#registro-numero').value === ''"), 'Se generó un número automático');
    await capturarGuia('nueva-guia');
    for (const width of [1280, 375, 320]) {
      await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
      assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'El registro desborda el viewport');
    }
    await evaluar("{const e=document.querySelector('#registro-cliente');e.value='Cliente';e.dispatchEvent(new Event('input'));document.querySelector('app-guia-registro form.busqueda').requestSubmit();}");
    await esperar(() => evaluar("document.querySelectorAll('app-guia-registro .clientes button').length === 6"));
    assert(await evaluar("document.querySelectorAll('app-guia-registro .clientes button')[5].disabled"), 'Se permitió seleccionar cliente inactivo');
    await capturarGuia('nueva-resultados-clientes');
    await evaluar("document.querySelector('app-guia-registro .clientes button').click()");
    await evaluar("for (const [id,valor] of [['registro-numero','007721'],['registro-docenas','1'],['registro-importe','1.50'],['registro-observaciones','PRUEBA UX043A CHROME SIMULADA']]) { const e=document.getElementById(id);e.value=valor;e.dispatchEvent(new Event('input')); }");
    await capturarGuia('nueva-cliente-seleccionado');
    await evaluar("[...document.querySelectorAll('app-guia-registro button')].find(b=>b.textContent.trim()==='Consultar número sin reenviar').click()");
    await esperar(() => evaluar("document.querySelector('app-guia-registro .recuperacion').textContent.includes('No se encontró')"));
    assert(intentosRegistro.length === 0 && escrituras === 0, 'Comprobar número creó una guía');
    await evaluar("document.querySelector('app-guia-registro form.registro').requestSubmit()");
    await esperar(() => evaluar("document.querySelector('app-guia-registro .error')?.textContent.includes('No se pudo confirmar')"));
    assert(intentosRegistro.length === 1 && escrituras === 1, 'Timeout provocó un reintento automático');
    assert(await evaluar("location.pathname === '/app/guias/nueva' && document.querySelector('app-guia-registro fieldset').disabled"), 'Se declaró éxito o desbloqueó el envío incierto');
    await evaluar("[...document.querySelectorAll('app-guia-registro button')].find(b=>b.textContent.trim()==='Consultar número sin reenviar').click()");
    await esperar(() => evaluar("document.querySelector('app-guia-registro .recuperacion').textContent.includes('Existe una guía')"));
    assert(await evaluar("location.pathname === '/app/guias/nueva'"), 'Se adoptó automáticamente una guía encontrada');
    await evaluar("[...document.querySelectorAll('app-guia-registro button')].find(b=>b.textContent.trim()==='Reintentar el mismo envío').click()");
    const fichaCreada = () => evaluar("location.pathname === '/app/guias/9001' && !!document.querySelector('app-guia-detalle .resumen') && ![...document.querySelectorAll('app-guia-detalle [role=status]')].some(e=>e.textContent.startsWith('Consultando'))");
    await esperar(fichaCreada);
    assert(intentosRegistro.length === 2 && escrituras === 1 && recibos.size === 1 && guiasCreadas.size === 1, 'Se duplicó el registro simulado');
    assert(intentosRegistro[0].clave === intentosRegistro[1].clave && intentosRegistro[0].cuerpo === intentosRegistro[1].cuerpo, 'Reintento cambió clave o cuerpo');
    assert(await evaluar("document.querySelector('app-guia-detalle .identidad').textContent.includes('007721') && document.querySelectorAll('app-guia-detalle .resumen article')[0].textContent.includes('1.50') && document.querySelectorAll('app-guia-detalle .resumen article')[1].textContent.includes('1.50') && document.body.textContent.includes('Guía registrada correctamente')"), 'Detalle no corresponde al recibo confirmado');
    await evaluar("document.querySelector('app-guia-detalle .acciones a').click()");
    await esperar(() => evaluar("document.querySelector('#guia-numero')?.value === '007721' && document.querySelector('app-guias tbody')?.textContent.includes('007721')"));
    // El contexto de búsqueda vive en memoria: verificarlo antes de recargar toda la aplicación.
    await evaluar("document.querySelector('app-guias tbody a[href=\"/app/guias/9001\"]').click()");
    await esperar(fichaCreada);
    await comando('Page.reload'); await esperar(fichaCreada);
    assert(intentosRegistro.length === 2 && escrituras === 1, 'Recargar repitió el POST');
    assert(!peticiones.some(p => p.startsWith('/api/admin/')), 'VENDEDOR consultó un endpoint administrativo');
    assert(await evaluar('localStorage.length === 0 && sessionStorage.length === 0'), 'Se persistió información en el navegador');
  } else if (!probarGuias) {
  await comando('Page.navigate', { url: 'http://localhost:4200/app/clientes' });
  await esperar(() => evaluar("document.querySelectorAll('tbody tr').length === 6"));
  assert(await evaluar("document.querySelector('h1').textContent === 'Clientes' && document.querySelectorAll('h1').length === 1"), 'Cabecera incorrecta');
  assert(peticiones.filter(p => p.startsWith('/api/clientes?')).length === 1, 'Carga inicial duplicada');
  for (const width of [375, 320]) {
    await comando('Emulation.setDeviceMetricsOverride', { width, height: 812, deviceScaleFactor: 1, mobile: true });
    await esperar(() => evaluar(`innerWidth === ${width}`));
    assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'Desbordamiento horizontal de la página');
    const top = await evaluar("document.querySelector('main').getBoundingClientRect().top");
    await evaluar("document.querySelector('.menu').focus()");
    await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13, text: '\r' });
    await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
    await esperar(() => evaluar("document.querySelector('dialog').open"));
    assert(await evaluar(`Math.abs(document.querySelector('main').getBoundingClientRect().top - ${top}) < 1`), 'El menú desplaza el contenido');
    await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
    await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
    // Chrome puede devolver el foco antes de despachar close: esperar también el estado Angular.
    await esperar(() => evaluar("!document.querySelector('dialog').open && document.activeElement.classList.contains('menu') && document.querySelector('.menu').getAttribute('aria-expanded') === 'false'"));
    await evaluar("document.querySelector('.menu').click()");
    await esperar(() => evaluar("!!document.querySelector('dialog a[href=\"/app/clientes\"]')"));
    await evaluar("document.querySelector('dialog a[href=\"/app/clientes\"]').click()");
    await esperar(() => evaluar("!document.querySelector('dialog').open && document.querySelector('.menu').getAttribute('aria-expanded') === 'false'"));
  }
  await evaluar("const n=document.querySelector('input[name=nombre]'); n.value='sin resultados'; n.dispatchEvent(new Event('input')); document.querySelector('form').requestSubmit()");
  await esperar(() => evaluar("document.body.textContent.includes('No hay clientes')"));
  await evaluar("document.querySelector('app-clientes .busqueda .limpiar').click()");
  await esperar(() => evaluar("document.querySelectorAll('tbody tr').length === 6"));
  assert(await evaluar('localStorage.length === 0 && sessionStorage.length === 0'), 'Se persistieron datos');
  assert(peticiones.filter(p => p.startsWith('/api/clientes?')).length === 3, 'Consultas repetidas durante la navegación móvil');
  await evaluar("const filtro=document.querySelector('input[name=nombre]'); filtro.value='Cliente'; filtro.dispatchEvent(new Event('input')); document.querySelector('form').requestSubmit()");
  await esperar(() => evaluar("document.querySelectorAll('tbody tr').length === 6"));
  await evaluar("document.querySelector('tbody a').click()");
  await esperar(() => evaluar("document.querySelectorAll('.resumen article').length === 4 && document.body.textContent.includes('000012')"));
  assert(await evaluar("location.pathname === '/app/clientes/1' && document.querySelectorAll('h1').length === 1 && document.querySelector('h1').textContent === 'Cliente simulado 1'"), 'Ruta o título de ficha incorrecto');
  assert(await evaluar("document.querySelectorAll('.resumen article')[0].textContent.includes('100.00') && document.querySelectorAll('.resumen article')[1].textContent.includes('50.00')"), 'Se mezclaron deuda y crédito');
  for (const width of [1280, 375, 320]) {
    await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
    await evaluar("document.querySelector('#tab-guias').focus()");
    await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'ArrowRight', code: 'ArrowRight', windowsVirtualKeyCode: 39 });
    await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'ArrowRight', code: 'ArrowRight', windowsVirtualKeyCode: 39 });
    await esperar(() => evaluar("document.querySelectorAll('.pago').length === 1 && document.activeElement.id === 'tab-pagos'"));
    for (const tab of ['credito', 'datos', 'guias']) {
      await evaluar(`document.querySelector('#tab-${tab}').click()`);
      await esperar(() => evaluar(`document.querySelector('#tab-${tab}').getAttribute('aria-selected') === 'true' && ![...document.querySelectorAll('[role=status]')].some(e => e.textContent.includes('Cargando'))`));
      assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'La ficha desborda el viewport');
    }
  }
  assert(peticiones.filter(p => p.startsWith('/api/clientes/1')).length === 6, 'Volver a pestañas repitió consultas');
  await evaluar("document.querySelector('app-ficha-cliente a').click()");
  await esperar(() => evaluar("location.pathname === '/app/clientes' && document.querySelectorAll('tbody tr').length === 6"));
  assert(await evaluar("document.querySelector('input[name=nombre]').value === 'Cliente'"), 'Se perdieron los filtros del listado');
  assert(await evaluar('localStorage.length === 0 && sessionStorage.length === 0'), 'La ficha persistió información');
  if (gestion) {
    await evaluar("document.querySelector('a[href=\"/app/clientes/nuevo\"]').click()");
    await esperar(() => evaluar("!!document.querySelector('#cliente-nombre')"));
    for (const width of [1280, 375, 320]) {
      await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
      assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'El formulario desborda la pantalla');
    }
    await evaluar("[...document.querySelectorAll('app-cliente-formulario button')].find(b=>b.textContent.trim()==='Cancelar').click()");
    await esperar(() => evaluar("!!document.querySelector('tbody a')"));
    assert(escrituras === 0, 'Cancelar envió una escritura');
    await evaluar("document.querySelector('a[href=\"/app/clientes/nuevo\"]').click()");
    await esperar(() => evaluar("!!document.querySelector('#cliente-nombre')"));
    await evaluar("for (const [id,valor] of [['cliente-nombre','PRUEBA UX033 CHROME SIMULADA'],['cliente-documento','00DOC-A'],['cliente-telefono','999000111'],['cliente-direccion','Dirección de prueba']]) { const e=document.getElementById(id); e.value=valor; e.dispatchEvent(new Event('input')); } document.querySelector('form').requestSubmit()");
    await esperar(() => evaluar("location.pathname === '/app/clientes/100' && document.body.textContent.includes('Cliente creado correctamente') && !!document.querySelector('.resumen')"));
    assert(escrituras === 1, 'Alta duplicada');
    await evaluar("document.querySelector('a[href=\"/app/clientes/100/editar\"]').click()");
    await esperar(() => evaluar("document.querySelector('#cliente-nombre')?.value === 'PRUEBA UX033 CHROME SIMULADA'"));
    assert(await evaluar("document.querySelector('#cliente-documento').value === '00DOC-A' && document.querySelector('#cliente-direccion').value === 'Dirección de prueba'"), 'Edición no precargó los datos');
    await evaluar("for (const [id,valor] of [['cliente-nombre','PRUEBA UX033 CHROME EDITADA'],['cliente-motivo','Corrección simulada']]) { const e=document.getElementById(id); e.value=valor; e.dispatchEvent(new Event('input')); } document.querySelector('form').requestSubmit()");
    await esperar(() => evaluar("location.pathname === '/app/clientes/100' && document.body.textContent.includes('Datos del cliente actualizados') && document.body.textContent.includes('PRUEBA UX033 CHROME EDITADA')"));
    for (const activo of [false, true]) {
      await evaluar("document.querySelector('a[href=\"/app/clientes/100/estado\"]').click()");
      await esperar(() => evaluar("!!document.querySelector('#cliente-motivo')"));
      await evaluar("{ const e=document.getElementById('cliente-motivo'); e.value='Cambio de estado simulado'; e.dispatchEvent(new Event('input')); document.querySelector('input[type=checkbox]').click(); document.querySelector('form').requestSubmit(); }");
      await esperar(() => evaluar(`location.pathname === '/app/clientes/100' && document.body.textContent.includes(${JSON.stringify(activo ? 'Cliente reactivado' : 'Cliente desactivado')})`));
      assert(clientes.get(100).activo === activo, 'El estado no corresponde al cambio solicitado');
    }
    assert(escrituras === 4 && recibos.size === 4 && clientes.get(100).version === 3, 'Cantidad o versionado de escrituras inesperado');
    await evaluar("document.querySelector('app-ficha-cliente a').click()");
    await esperar(() => evaluar("!!document.querySelector('input[name=nombre]')"));
    await evaluar("document.querySelector('app-clientes .busqueda .limpiar').click()");
    await esperar(() => evaluar("document.querySelectorAll('tbody tr').length === 7"));
    assert(await evaluar("document.querySelector('tbody').textContent.includes('PRUEBA UX033 CHROME EDITADA') && localStorage.length === 0 && sessionStorage.length === 0"), 'El listado no refleja el cambio o se persistieron datos');
  }
  } else {
    await comando('Page.navigate', { url: 'http://localhost:4200/app/guias' });
    await esperar(() => evaluar("document.querySelector('h1')?.textContent === 'Guías' && !!document.querySelector('#guia-numero')"));
    assert(!peticiones.some(p => p.startsWith('/api/guias')), 'Se inventó un listado general inicial');
    await capturarGuia('busqueda-numero');
    for (const width of [1280, 375, 320]) {
      await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
      assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'La búsqueda desborda la pantalla');
    }
    async function buscarGuia(numero) {
      await evaluar(`{const e=document.querySelector('#guia-numero'); e.value=${JSON.stringify(numero)}; e.dispatchEvent(new Event('input')); document.querySelector('app-guias form').requestSubmit();}`);
    }
    await buscarGuia('000012');
    await esperar(() => evaluar("document.querySelector('app-guias tbody')?.textContent.includes('000012') && document.querySelector('app-guias tbody')?.textContent.includes('Cliente simulado 1')"));
    assert(await evaluar("document.querySelector('app-guias tbody').textContent.includes('25/11/2026') && document.querySelector('app-guias tbody').textContent.includes('S/ 100.00')"), 'Fecha o moneda incorrecta');
    await capturarGuia('resultado-numero');
    for (const width of [1280, 375, 320]) {
      await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
      assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'La tabla desborda la página');
    }
    for (const guia of guiasSimuladas) {
      await buscarGuia(guia.numeroGuia);
      await esperar(() => evaluar(`document.querySelector('app-guias tbody td')?.textContent.trim() === ${JSON.stringify(guia.numeroGuia)} && document.querySelector('app-guias tbody')?.textContent.includes(${JSON.stringify('Cliente simulado ' + guia.clienteId)})`));
      assert(await evaluar(`document.querySelector('app-guias tbody td:nth-child(4)').textContent.includes(${JSON.stringify(guia.importeVigente.toFixed(2))}) && document.querySelector('app-guias tbody td:nth-child(5)').textContent.includes(${JSON.stringify(guia.saldoPendiente.toFixed(2))})`), 'Importes no corresponden a la respuesta simulada');
    }
    const antes = peticiones.filter(p => p.startsWith('/api/guias?')).length;
    await buscarGuia('970008'); assert(peticiones.filter(p => p.startsWith('/api/guias?')).length === antes, 'Búsqueda idéntica duplicada');
    await buscarGuia('999999'); await esperar(() => evaluar("document.body.textContent.includes('No existe una guía')"));
    await evaluar("[...document.querySelectorAll('app-guias button')].find(b=>b.textContent.trim()==='Limpiar búsqueda').click()");
    await evaluar("[...document.querySelectorAll('.modos button')].find(b=>b.textContent.trim()==='Por cliente').click()");
    await esperar(() => evaluar("!!document.querySelector('#guia-cliente')"));
    await evaluar("{const e=document.querySelector('#guia-cliente');e.value='Cliente';e.dispatchEvent(new Event('input'));document.querySelector('app-guias form').requestSubmit();}");
    await esperar(() => evaluar("document.querySelectorAll('.clientes button').length === 6"));
    const nombresAntes = peticiones.filter(p => p === '/api/clientes/6').length;
    await capturarGuia('busqueda-clientes');
    await evaluar("document.querySelectorAll('.clientes button')[5].click()");
    await esperar(() => evaluar("document.querySelectorAll('app-guias tbody tr').length === 3"));
    assert(peticiones.filter(p => p === '/api/clientes/6').length === nombresAntes, 'Consulta por fila para completar nombres');
    assert(await evaluar("[...document.querySelectorAll('[aria-label=\"Paginación de guías\"] button')].find(b=>b.textContent.trim()==='Siguiente').disabled"), 'Se ignoró hasNext=false');
    await capturarGuia('resultado-cliente');
    await evaluar("document.querySelector('app-guias tbody td:nth-child(2) a').click()");
    await esperar(() => evaluar("location.pathname === '/app/clientes/6' && !!document.querySelector('.identidad')"));
    await evaluar("document.querySelector('.lateral a[href=\"/app/guias\"]').click()");
    await esperar(() => evaluar("location.pathname === '/app/guias' && document.querySelectorAll('app-guias tbody tr').length === 3"));
    assert(await evaluar("document.querySelector('.modos button[aria-pressed=true]').textContent === 'Por cliente'"), 'Se perdió la búsqueda al volver');
    await evaluar("document.querySelector('.menu').focus()");
    await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13, text: '\r' });
    await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Enter', code: 'Enter', windowsVirtualKeyCode: 13 });
    await esperar(() => evaluar("!!document.querySelector('dialog a[href=\"/app/guias\"]')"));
    await evaluar("document.querySelector('dialog a[href=\"/app/guias\"]').click()");
    await esperar(() => evaluar("!document.querySelector('dialog').open"));
    if (probarDetalle) {
      const fichaLista = () => evaluar("!!document.querySelector('app-guia-detalle .resumen') && ![...document.querySelectorAll('app-guia-detalle [role=status]')].some(e=>e.textContent.startsWith('Consultando'))");
      for (const g of [guiaConCeros, ...guiasSimuladas]) {
        await evaluar("[...document.querySelectorAll('.modos button')].find(b=>b.textContent.trim()==='Por número').click()");
        await esperar(() => evaluar("!!document.querySelector('#guia-numero')"));
        await buscarGuia(g.numeroGuia);
        await esperar(() => evaluar(`document.querySelector('app-guias tbody td')?.textContent.trim() === ${JSON.stringify(g.numeroGuia)}`));
        await evaluar("document.querySelector('app-guias tbody td:first-child a').click()");
        await esperar(fichaLista);
        assert(await evaluar(`location.pathname === '/app/guias/${g.id}' && document.querySelector('app-guia-detalle .identidad').textContent.includes(${JSON.stringify(g.numeroGuia)})`), 'Número o ID de detalle incorrecto');
        assert(await evaluar(`document.querySelectorAll('app-guia-detalle .resumen article')[0].textContent.includes(${JSON.stringify(g.importeVigente.toFixed(2))}) && document.querySelectorAll('app-guia-detalle .resumen article')[1].textContent.includes(${JSON.stringify(g.saldoPendiente.toFixed(2))})`), 'Importe o saldo del detalle incorrecto');
        const cobros = g.id === 11 ? [] : cobranzasDetalle(g.clienteId);
        // La guía con ceros pertenece al mismo cliente que el caso A, sin cobranzas.
        assert(await evaluar(`document.querySelectorAll('app-guia-detalle .cobranza').length === ${cobros.length}`), 'Aplicaciones o ingresos duplicados');
        assert(await evaluar("document.querySelector('[aria-label=\"Historial de ajustes\"]').textContent.includes('Actor de ajuste simulado')"), 'Actor de auditoría incorrecto');
        if (g.numeroGuia === '970005') {
          assert(await evaluar("document.querySelector('app-guia-detalle .cobranza p').textContent.includes('170.00') && document.querySelector('app-guia-detalle .cobranza table').textContent.includes('120.00') && document.querySelector('app-guia-detalle .resumen article:last-child').textContent.includes('50.00')"), 'Se confundió pago, aplicación o crédito');
          await capturarGuia('detalle');
        }
        for (const width of [1280, 375, 320]) {
          await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
          assert(await evaluar('document.documentElement.scrollWidth <= innerWidth'), 'El detalle desborda la página');
        }
        assert(await evaluar("document.querySelectorAll('app-guia-detalle form,input').length === 0"), 'Se habilitó escritura en el detalle');
        await evaluar("document.querySelector('app-guia-detalle .acciones a').click()");
        await esperar(() => evaluar(`document.querySelector('#guia-numero')?.value === ${JSON.stringify(g.numeroGuia)} && document.querySelectorAll('app-guias tbody tr').length === 1`));
      }
      await evaluar("document.querySelector('app-guias tbody td:nth-child(2) a').click()");
      await esperar(() => evaluar("location.pathname === '/app/clientes/6' && document.querySelectorAll('app-ficha-cliente .tabla tbody tr').length === 3"));
      await evaluar("document.querySelector('app-ficha-cliente .tabla tbody td:first-child a').click()");
      await esperar(fichaLista);
      assert(await evaluar("location.pathname === '/app/guias/106' && document.querySelector('app-guia-detalle .identidad').textContent.includes('970006')"), 'El enlace desde cliente no usa el ID real de guía');
      await evaluar("document.querySelector('app-guia-detalle .acciones a').click()");
      await esperar(() => evaluar("document.querySelector('#guia-numero')?.value === '970008'"));
    }
    assert(await evaluar('localStorage.length === 0 && sessionStorage.length === 0'), 'Se persistieron datos de guías');
    assert(escrituras === 0, 'El ensayo de Guías realizó escrituras');
  }
  assert(fallos.length === 0, 'Se detectaron errores en la simulación');
  if (!probarFichaVisual && !probarClientesVisual && !probarCobranzasVisual && !correccionGuias && !finanzasGuias && !probarCobranzas && !registroCobranzas && !creditoExistente && !reversionPagos && !probarDeudas && !probarIngresos && !probarMovimientos && !probarBodySecret) {
  console.log(JSON.stringify({ resultado: 'OK', transporte: 'HTTP simulado, sin backend ni SQL', gestion, guias: probarGuias, detalle_guias: probarDetalle, registro_guias: registroGuias, escrituras_simuladas: escrituras, viewports: [1280, 375, 320], comprobaciones: registroGuias ? ['cliente real de respuesta', 'inactivo no seleccionable', 'número no automático', 'ceros iniciales', 'consulta antes de guardar', 'CSRF vigente', 'timeout después de persistir en memoria', 'sin reintento automático', 'consulta sin adoptar', 'replay misma clave/cuerpo', 'un registro simulado', 'HTTP 201 y detalle', 'recarga sin POST', 'VENDEDOR sin reportes', 'sin almacenamiento'] : probarGuias ? ['sin listado general inventado', 'ceros iniciales', 'ocho guías simuladas', 'cliente real de respuesta', 'fechas y PEN', 'sin duplicados', 'vacío 404', 'selección por cliente', 'sin N+1', 'hasNext', 'regreso con búsqueda', 'menú móvil y teclado', 'sin almacenamiento', ...(probarDetalle ? ['detalle por ID', 'apertura desde cliente', 'ocho importes y saldos simulados', 'pago/aplicación/crédito separados', 'actor y registro de ajuste', 'sin escrituras en ficha'] : [])] : ['restauración de ruta', 'seis filas simuladas', 'sin duplicación inicial', 'menú superpuesto', 'teclado y foco', 'enlace móvil', 'sin desbordamiento', 'búsqueda vacía', 'limpiar búsqueda', 'ficha por ID', 'deuda y crédito independientes', 'cuatro pestañas', 'ceros iniciales', 'sin consultas repetidas al cambiar pestaña', 'regreso con filtros', 'sin almacenamiento persistente', ...(gestion ? ['alta', 'edición precargada', 'cancelación sin escritura', 'desactivación y reactivación', 'CSRF recién renovado', 'recibos y versión', 'listado actualizado'] : [])] }));
  }
} finally {
  if (socket?.readyState === WebSocket.OPEN) { try { await comando('Browser.close', {}, true); } catch {} socket.close(); }
  chrome.kill();
}
