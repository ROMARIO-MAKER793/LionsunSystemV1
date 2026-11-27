// Fixtures exclusivos de 04.3B-2. Sin transporte hacia backend/SQL ni cálculos de saldos.
export function simulacionFinanciera() {
  let rol = 'ADMINISTRADOR', token = '', tokens = 0, cambios = 0;
  const fallos = [], intentos = [], recibos = new Map(), respuestasPerdidas = new Set();
  const crear = (id, numeroGuia) => ({ id, numeroGuia, clienteId: 1, vendedorId: 1, fechaEntrega: '2026-01-02', cantidadDocenas: 2,
    observaciones: 'Fixture exclusivo UX043B2', origen: 'NUEVA', importeInicial: 100, saldoInicial: 100, importeVigente: 100,
    saldoPendiente: id === 9003 ? 0 : 100, version: 7, estado: 'VIGENTE', operacionAnulacionId: null, fechaAnulacion: null });
  const guias = new Map([[9003, crear(9003, '008853')], [9004, crear(9004, '008854')]]);
  const devolver = (datos, status = 200) => ({ status, body: JSON.stringify(datos) });
  function responder(request, url) {
    const cabecera = nombre => Object.entries(request.headers).find(([k]) => k.toLowerCase() === nombre.toLowerCase())?.[1];
    const ruta = url.pathname;
    if (request.method === 'GET') {
      if (ruta === '/api/auth/me') return devolver({ id: 1, nombre: 'Prueba financiera', username: 'fixture', rol, activo: true });
      if (ruta === '/api/auth/csrf') { token = 'fixture-financiero-' + (++tokens); return devolver({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token }); }
      if (/^\/api\/guias\/900[34]$/.test(ruta)) return devolver(guias.get(Number(ruta.split('/')[3])));
      if (ruta === '/api/clientes/1') return devolver({ id: 1, nombre: 'Cliente financiero simulado', documento: null, activo: true });
      if (ruta === '/api/clientes/1/credito') return devolver({ clienteId: 1, creditoDisponibleTotal: cambios >= 3 ? 100 : cambios >= 1 ? 20 : 0 });
      if (ruta === '/api/clientes/1/cobranzas') return devolver({ content: [], page: 0, size: 20, hasNext: false });
      if (ruta === '/api/admin/clientes/1/movimientos-guias' && rol !== 'VENDEDOR') return devolver({ clienteId: 1, filtros: { guiaId: Number(url.searchParams.get('guiaId')) }, zonaNegocio: 'America/Lima', movimientos: { contenido: [], page: 0, size: 20, hasNext: false } });
      fallos.push('GET inesperado ' + ruta); return devolver({}, 404);
    }
    if (ruta === '/api/auth/logout' && request.method === 'POST') return devolver(null, 204);
    const monetaria = request.method === 'PATCH' && /^\/api\/guias\/900[34]\/importe$/.test(ruta);
    const anular = request.method === 'POST' && /^\/api\/admin\/guias\/900[34]\/anulacion$/.test(ruta);
    if (!monetaria && !anular) { fallos.push('Escritura inesperada'); return devolver({}, 405); }
    const id = Number(ruta.split('/')[monetaria ? 3 : 4]), g = guias.get(id), clave = cabecera('Idempotency-Key');
    const tipo = monetaria ? 'importe' : 'anulacion';
    intentos.push({ tipo, id, clave, cuerpo: request.postData, token: cabecera('X-XSRF-TOKEN') });
    if (!clave || cabecera('X-XSRF-TOKEN') !== token || cabecera('Authorization')) { fallos.push('Protección ausente'); return devolver({ codigo: 'CSRF_INVALIDO' }, 403); }
    if (rol === 'LECTOR' || (!monetaria && rol !== 'ADMINISTRADOR') || (rol === 'VENDEDOR' && g.vendedorId !== 1)) return devolver({}, 403);
    if (monetaria && rol === 'VENDEDOR' && id === 9003) return devolver({}, 409); // Antecedentes, no saldo.
    if (recibos.has(clave)) {
      const anterior = recibos.get(clave);
      if (anterior.cuerpo !== request.postData || anterior.tipo !== tipo || anterior.id !== id) { fallos.push('Replay diferente'); return devolver({}, 409); }
      return anterior.respuesta;
    }
    const cuerpo = JSON.parse(request.postData);
    if (g.estado !== 'VIGENTE' || cuerpo.version !== g.version) return devolver({}, 409);
    const permitidas = monetaria ? ['version', 'motivo', 'nuevoImporte'] : ['version', 'motivo'];
    if (Object.keys(cuerpo).some(k => !permitidas.includes(k)) || !cuerpo.motivo?.trim()) { fallos.push('Cuerpo fuera de contrato'); return devolver({}, 400); }
    let datos;
    if (monetaria) {
      // Respuestas fijas conciliadas con los ejemplos del backend, sin calcular diferencias.
      if (!request.postData.includes(id === 9003 ? '"nuevoImporte":80.00' : '"nuevoImporte":120.00')) { fallos.push('Importe inesperado'); return devolver({}, 400); }
      const despues = { ...g, importeVigente: id === 9003 ? 80 : 120, saldoPendiente: id === 9003 ? 0 : 120, version: 8 };
      guias.set(id, despues);
      datos = id === 9003 ? { version: 2, operacionId: 200, guia: despues, clienteId: 1, actorId: 1, motivo: cuerpo.motivo,
        importeAnterior: 100, nuevoImporte: 80, diferencia: -20, ajusteId: 300, aplicadoAnterior: 100, aplicadoFinal: 80, saldoPendienteFinal: 0,
        compensaciones: [{ compensacionId: 42, aplicacionId: 22, pagoId: 2, monto: 10 }, { compensacionId: 41, aplicacionId: 11, pagoId: 1, monto: 10 }],
        creditoLiberado: 20, fechaEfectiva: '2026-11-27', registradoEn: '2026-11-27T17:00:00Z', versionGuia: 8 }
        : { version: 1, operacionId: 201, guia: despues };
    } else {
      const despues = { ...g, importeVigente: 0, saldoPendiente: 0, version: 9, estado: 'ANULADA', operacionAnulacionId: id === 9003 ? 202 : 203, fechaAnulacion: '2026-11-27' };
      guias.set(id, despues);
      datos = { version: 1, operacionId: despues.operacionAnulacionId, guiaId: id, clienteId: 1, numeroGuia: g.numeroGuia, actorId: 1, motivo: cuerpo.motivo,
        registradoEn: '2026-11-27T17:05:00Z', fechaEfectiva: '2026-11-27', versionAnterior: 8, versionFinal: 9,
        obligacionAnterior: id === 9003 ? 80 : 120, ajusteId: id === 9003 ? 301 : 302, importeAjuste: id === 9003 ? 80 : 120,
        compensaciones: id === 9003 ? [{ compensacionId: 43, aplicacionId: 11, pagoId: 1, monto: 80 }] : [], creditoLiberado: id === 9003 ? 80 : 0, obligacionFinal: 0, saldoFinal: 0 };
    }
    cambios++;
    const respuesta = devolver(datos, monetaria ? 200 : 201);
    recibos.set(clave, { tipo, id, cuerpo: request.postData, respuesta });
    if (id === 9003 && !respuestasPerdidas.has(tipo)) { respuestasPerdidas.add(tipo); return { perderRespuesta: true }; }
    return respuesta;
  }
  async function ejecutar({ comando, evaluar, esperar, assert }) {
    const detalleListo = (numero = '008853') => evaluar(`document.querySelector('app-guia-detalle .identidad')?.textContent.includes('${numero}')`);
    const formularioListo = () => evaluar("!!document.querySelector('#operacion-motivo')");
    const click = texto => evaluar(`[...document.querySelectorAll('app-guia-operacion button')].find(b=>b.textContent.includes(${JSON.stringify(texto)})).click()`);
    const completar = async importe => evaluar(`{
      const i=document.querySelector('#operacion-importe'); if(i){i.value=${JSON.stringify(importe)};i.dispatchEvent(new Event('input'));}
      const m=document.querySelector('#operacion-motivo');m.value='Motivo Chrome';m.dispatchEvent(new Event('input'));
      const c=document.querySelector('#operacion-confirmar');if(!c.checked)c.click();
    }`);
    const cambiarRol = async nuevo => {
      rol = nuevo; await evaluar('window.__recargaFinanciera=true'); await comando('Page.reload');
      await esperar(() => evaluar("!window.__recargaFinanciera && !!document.querySelector('app-guia-detalle .identidad')"));
    };
    await comando('Page.navigate', { url: 'http://localhost:4200/app/guias/9003' }); await esperar(() => detalleListo());
    await cambiarRol('LECTOR'); assert(await evaluar("!document.querySelector('a[href$=\"/importe\"]')&&!document.querySelector('a[href$=\"/anular\"]')"), 'LECTOR recibió acciones');
    await cambiarRol('VENDEDOR'); assert(await evaluar("!!document.querySelector('a[href=\"/app/guias/9003/importe\"]')&&!document.querySelector('a[href$=\"/anular\"]')"), 'Permisos de vendedor incorrectos');
    await evaluar("document.querySelector('a[href=\"/app/guias/9003/importe\"]').click()"); await esperar(formularioListo); await completar('80');
    await evaluar("document.querySelector('app-guia-operacion form').requestSubmit()"); await esperar(() => evaluar("document.querySelector('app-guia-operacion .error')?.textContent.includes('antecedentes')"));
    assert(cambios === 0, 'Vendedor corrigió guía con antecedentes');
    // Abandonar expresamente el intento rechazado; todo ocurre en el perfil de prueba.
    await evaluar('window.confirm=()=>true'); await click('Cancelar'); await esperar(() => detalleListo()); await cambiarRol('ADMINISTRADOR');
    for (const id of [9003, 9004]) {
      if (id === 9004) { await comando('Page.navigate', { url: 'http://localhost:4200/app/guias/9004' }); await esperar(() => detalleListo('008854')); }
      await evaluar(`document.querySelector('a[href="/app/guias/${id}/importe"]').click()`); await esperar(formularioListo);
      assert(await evaluar("document.querySelector('#operacion-importe').value==='100.00' && document.body.textContent.includes('Cliente financiero simulado')"), 'Precarga monetaria incorrecta');
      for (const width of [1280,375,320]) {
        await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
        assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'), 'Formulario monetario desborda');
      }
      if (id === 9003) { await click('Cancelar'); await esperar(() => detalleListo()); assert(cambios === 0, 'Cancelar escribió'); await evaluar("document.querySelector('a[href=\"/app/guias/9003/importe\"]').click()"); await esperar(formularioListo); }
      await completar(id === 9003 ? '80' : '120');
      const previos = intentos.length;
      await evaluar("document.querySelector('app-guia-operacion form').requestSubmit();document.querySelector('app-guia-operacion form').requestSubmit()");
      if (id === 9003) {
        await esperar(() => evaluar("document.querySelector('app-guia-operacion .error')?.textContent.includes('No se pudo confirmar')"));
        assert(intentos.length === previos + 1, 'Doble PATCH o repetición automática'); await click('Consultar guía actual');
        await esperar(() => evaluar("document.querySelectorAll('app-guia-operacion aside').length===2"));
        assert(intentos.length === previos + 1, 'Consultar repitió PATCH'); await click('Reintentar el mismo');
      }
      await esperar(() => evaluar("document.querySelector('.resultado-operacion h2')?.textContent==='Importe corregido'"));
      if (id === 9003) {
        const a = intentos.at(-2), b = intentos.at(-1); assert(a.clave === b.clave && a.cuerpo === b.cuerpo && a.token !== b.token, 'Replay monetario diferente');
        assert(await evaluar("document.querySelector('.resultado-operacion').textContent.includes('S/ 20.00') && document.querySelectorAll('.resultado-operacion li')[0].textContent.includes('Aplicación ID 22') && document.querySelectorAll('.resultado-operacion li')[1].textContent.includes('Aplicación ID 11')"), 'No conserva crédito/orden de compensaciones');
      } else assert(await evaluar("!document.querySelector('.resultado-operacion').textContent.includes('Crédito liberado por esta operación')"), 'v1 inventó crédito liberado');
    }
    for (const id of [9003, 9004]) {
      await comando('Page.navigate', { url: `http://localhost:4200/app/guias/${id}` }); await esperar(() => detalleListo(id === 9003 ? '008853' : '008854'));
      await evaluar(`document.querySelector('a[href="/app/guias/${id}/anular"]').click()`); await esperar(formularioListo);
      assert(await evaluar("!document.querySelector('#operacion-importe') && document.body.textContent.includes('los pagos originales y el historial')"), 'Anulación no explica conservación');
      for (const width of [1280,375,320]) {
        await comando('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: width < 760 });
        assert(await evaluar('document.documentElement.scrollWidth<=innerWidth'), 'Anulación desborda');
      }
      await completar(''); const previos = intentos.length;
      await evaluar("document.querySelector('app-guia-operacion form').requestSubmit();document.querySelector('app-guia-operacion form').requestSubmit()");
      if (id === 9003) {
        await esperar(() => evaluar("document.querySelector('app-guia-operacion .error')?.textContent.includes('No se pudo confirmar')"));
        assert(intentos.length === previos + 1, 'Doble anulación'); await click('Consultar guía actual');
        await esperar(() => evaluar("[...document.querySelectorAll('app-guia-operacion aside')].some(a=>a.textContent.includes('Anulada'))"));
        assert(intentos.length === previos + 1, 'Consultar anulada repitió POST'); await click('Reintentar el mismo');
      }
      await esperar(() => evaluar("document.querySelector('.resultado-operacion h2')?.textContent==='Anulación confirmada' && document.querySelector('app-guia-detalle .identidad')?.textContent.includes('Anulada')"));
      assert(await evaluar("!document.querySelector('a[href$=\"/anular\"]')&&!document.querySelector('a[href$=\"/importe\"]')"), 'Ofrece otra anulación');
      assert(await evaluar(`document.querySelector('.resultado-operacion').textContent.includes('${id === 9003 ? 'S/ 80.00' : 'S/ 0.00'}')`), 'Crédito de anulación incorrecto');
    }
    assert(cambios === 4 && recibos.size === 4, 'Se duplicaron operaciones');
    const a = intentos.at(-3), b = intentos.at(-2); assert(a.tipo === 'anulacion' && a.clave === b.clave && a.cuerpo === b.cuerpo && a.token !== b.token, 'Replay de anulación diferente');
    await evaluar("document.querySelector('.menu').click()"); await esperar(() => evaluar("document.querySelector('dialog')?.open"));
    await comando('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 }); await comando('Input.dispatchKeyEvent', { type: 'keyUp', key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
    await esperar(() => evaluar("!document.querySelector('dialog').open && document.activeElement===document.querySelector('.menu')"));
    await evaluar("document.querySelector('.menu').click()"); await esperar(() => evaluar("document.querySelector('dialog')?.open")); await evaluar("document.querySelector('dialog .salir').click()"); await esperar(() => evaluar("location.pathname==='/login'"));
    assert(await evaluar("!document.querySelector('.resultado-operacion') && localStorage.length===0 && sessionStorage.length===0"), 'Logout no limpió datos');
    assert(fallos.length === 0, 'Fallos en fixtures financieros');
    console.log(JSON.stringify({ resultado: 'OK', transporte: 'HTTP simulado, sin backend ni SQL', operaciones_financieras: true, cambios_simulados: cambios, intentos: intentos.length, viewports: [1280,375,320], comprobaciones: ['roles','vendedor con antecedentes rechazado','precarga exacta','recibos v1/v2','orden de compensaciones','crédito separado','cancelar','doble envío','timeout y replay de ambas operaciones','GET sin adoptar','estado ANULADA','numeración conservada','sin nueva cobranza','móvil y teclado','logout','sin almacenamiento'] }));
  }
  return { responder, ejecutar };
}
