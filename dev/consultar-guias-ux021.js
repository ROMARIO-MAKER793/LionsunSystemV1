// Ejecutar como Snippet en Chrome, con sesión iniciada en localhost:4200.
// Solo GET; no solicita ni imprime credenciales, cookies o tokens. No ejecuta el generador.
void (async () => {
  if (!['localhost', '127.0.0.1'].includes(location.hostname) || location.port !== '4200' || location.protocol !== 'http:') {
    throw new Error('Ejecutar únicamente en Angular local, puerto 4200.');
  }
  async function leer(ruta) {
    const respuesta = await fetch(ruta, { method: 'GET', credentials: 'include', headers: { 'X-Requested-With': 'XMLHttpRequest' }, cache: 'no-store' });
    if (!respuesta.ok) throw new Error('Consulta detenida: HTTP ' + respuesta.status + ' en ' + ruta.split('?')[0]);
    return respuesta.json();
  }
  const identidad = await leer('/api/auth/me');
  if (!identidad.activo || !['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'].includes(identidad.rol)) throw new Error('Se necesita sesión de lectura válida.');
  const clientes = await leer('/api/clientes?nombre=PRUEBA%20UX021-01%20&page=0&size=100');
  if (!Array.isArray(clientes) || clientes.length >= 100) throw new Error('No se pudo obtener el conjunto acotado de clientes de prueba.');
  const nombres = new Map(clientes.filter(c => c.nombre.startsWith('PRUEBA UX021-01 ')).map(c => [c.id, c.nombre]));
  const filas = [];
  const escenarios = ['A', 'B', 'C', 'D', 'E', 'F', 'F', 'F'];
  for (let i = 0; i < 8; i++) {
    const numero = String(970001 + i);
    const guia = await leer('/api/guias?numero=' + numero);
    if (guia.numeroGuia !== numero || typeof guia.clienteId !== 'number' || typeof guia.importeVigente !== 'number' || typeof guia.saldoPendiente !== 'number') throw new Error('Contrato de guía inesperado.');
    const nombre = nombres.get(guia.clienteId);
    filas.push({ numero: guia.numeroGuia, cliente: nombre ?? ('Cliente ID ' + guia.clienteId),
      clienteDelEscenario: !!nombre && nombre.startsWith('PRUEBA UX021-01 ' + escenarios[i] + ' - '),
      entrega: guia.fechaEntrega, importeVigente: guia.importeVigente, saldoPendiente: guia.saldoPendiente, estado: guia.estado });
  }
  console.table(filas);
  console.info('Ocho consultas reales completadas. Los importes son respuestas del backend, sin recálculo. Contrastar con el escenario aprobado.');
})().catch(error => console.error(error instanceof Error && error.message.startsWith('Consulta detenida:') ? error.message : 'No se completó la consulta de las ocho guías; revisar sesión, origen y contratos.'));
