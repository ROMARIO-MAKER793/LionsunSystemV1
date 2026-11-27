import { importeCanonico } from '../guias/registro-guia.model';
import { decimal, entero, fecha, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';

export const metodosPago = { EFECTIVO: 'Efectivo', YAPE: 'Yape', PLIN: 'Plin', TRANSFERENCIA_BCP: 'Transferencia BCP' };
export type MetodoPago = keyof typeof metodosPago;
export interface RegistroCobranza {
  clienteId: number; monto: string; metodoPago: MetodoPago; fechaPago: string;
  modoDistribucion: 'FIFO' | 'GUIA'; guiaId?: number; referencia: string | null; observaciones: string | null;
}
export interface AplicacionRegistrada { aplicacionId: number; guiaId: number; importeAplicado: string; saldoPendiente: string }
export interface ReciboCobranza {
  versionContrato: number; operacionId: number; cobranzaId: number; pagoId: number; codigoPago: string;
  monto: string; metodoPago: MetodoPago; fechaPago: string; fechaAplicacion: string;
  aplicaciones: AplicacionRegistrada[]; importeTotalAplicado: string; creditoGenerado: string;
}
export interface GuiaParaCobro {
  id: number; clienteId: number; numeroGuia: string; importeVigente: string; saldoPendiente: string; fechaEntrega: string; estado: string;
}
export function jsonCobranza(d: Readonly<RegistroCobranza>): string {
  const monto = importeCanonico(d.monto);
  if (!monto || !Number.isInteger(d.clienteId) || d.clienteId <= 0 || !Object.hasOwn(metodosPago, d.metodoPago) ||
      !['FIFO', 'GUIA'].includes(d.modoDistribucion) || (d.modoDistribucion === 'GUIA' && (!Number.isInteger(d.guiaId) || d.guiaId! <= 0))) return invalido();
  // Proyección cerrada: nunca enviar actor, crédito anterior ni distribuciones calculadas.
  const campos = { clienteId: d.clienteId, metodoPago: d.metodoPago, fechaPago: d.fechaPago,
    modoDistribucion: d.modoDistribucion, ...(d.modoDistribucion === 'GUIA' ? { guiaId: d.guiaId } : {}),
    referencia: d.referencia, observaciones: d.observaciones };
  return JSON.stringify(campos).slice(0, -1) + ',"monto":' + monto + '}';
}
export function leerReciboCobranza(json: string, d: Readonly<RegistroCobranza>, actorId: number): ReciboCobranza {
  const r = jsonExacto(json), versionContrato = entero(r['versionContrato']);
  if (![1, 2, 4].includes(versionContrato) || (versionContrato === 1 && d.modoDistribucion !== 'GUIA') ||
      (versionContrato === 2 && d.modoDistribucion !== 'FIFO')) return invalido();
  const monto = decimal(r['monto']), metodoPago = texto(r['metodoPago']) as MetodoPago, fechaPago = fecha(r['fechaPago']);
  const codigoPago = texto(r['codigoPago']);
  if (monto !== importeCanonico(d.monto) || metodoPago !== d.metodoPago || fechaPago !== d.fechaPago || !codigoPago.trim()) return invalido();
  const aplicacion = (a: Record<string, unknown>, guiaId?: number): AplicacionRegistrada => {
    const importeAplicado = decimal(a['importeAplicado']); if (importeAplicado === '0.00') return invalido();
    return { aplicacionId: entero(a['aplicacionId']), guiaId: guiaId ?? entero(a['guiaId']), importeAplicado, saldoPendiente: decimal(a['saldoPendiente']) };
  };
  let aplicaciones: AplicacionRegistrada[];
  if (versionContrato === 1) {
    if (decimal(r['importeAplicado']) !== monto) return invalido();
    aplicaciones = [aplicacion(r, d.guiaId)];
  } else {
    if (!Array.isArray(r['aplicaciones'])) return invalido();
    aplicaciones = r['aplicaciones'].map(a => aplicacion(objeto(a)));
    if (versionContrato === 2 && !aplicaciones.length) return invalido();
  }
  if (new Set(aplicaciones.map(a => a.aplicacionId)).size !== aplicaciones.length || new Set(aplicaciones.map(a => a.guiaId)).size !== aplicaciones.length) return invalido();
  let creditoGenerado = '0.00', importeTotalAplicado = monto;
  if (versionContrato === 4) {
    if (texto(r['modoDistribucion']) !== d.modoDistribucion || entero(r['actorId']) !== actorId) return invalido();
    instante(r['registradoEn']); creditoGenerado = decimal(r['creditoGenerado']); importeTotalAplicado = decimal(r['importeTotalAplicado']);
  }
  // Validar la coherencia del recibo sin decidir destinos ni recalcular saldos.
  // BigInt se usa solo para esta igualdad; lo mostrado procede de los campos del servidor.
  const centavos = (valor: string) => BigInt(valor.replace('.', ''));
  if (aplicaciones.reduce((total, a) => total + centavos(a.importeAplicado), 0n) !== centavos(importeTotalAplicado) ||
      centavos(importeTotalAplicado) + centavos(creditoGenerado) !== centavos(monto)) return invalido();
  return { versionContrato, operacionId: entero(r['operacionId']), cobranzaId: entero(r['cobranzaId']), pagoId: entero(r['pagoId']),
    codigoPago, monto, metodoPago, fechaPago, fechaAplicacion: fecha(r['fechaAplicacion']), aplicaciones, creditoGenerado, importeTotalAplicado };
}
export function leerGuiasParaCobro(json: string, clienteId: number, page: number) {
  const p = jsonExacto(json);
  if (entero(p['page'], 0) !== page || entero(p['size']) !== 20 || typeof p['hasNext'] !== 'boolean' || !Array.isArray(p['content']) || p['content'].length > 20) return invalido();
  const content = p['content'].map(fila => {
    const g = objeto(fila), numeroGuia = texto(g['numeroGuia']), estado = texto(g['estado']);
    if (entero(g['clienteId']) !== clienteId || !/^[0-9]{6}$/.test(numeroGuia) || !['VIGENTE', 'ANULADA'].includes(estado)) return invalido();
    return { id: entero(g['id']), clienteId, numeroGuia, estado, fechaEntrega: fecha(g['fechaEntrega']), importeVigente: decimal(g['importeVigente']), saldoPendiente: decimal(g['saldoPendiente']) };
  });
  return { content, hasNext: p['hasNext'] as boolean };
}
export function leerCredito(json: string, clienteId: number): string {
  const r = jsonExacto(json); if (entero(r['clienteId']) !== clienteId) return invalido(); return decimal(r['creditoDisponibleTotal']);
}
export function leerConsultaPagos(json: string, clienteId: number) {
  const p = jsonExacto(json); if (!Array.isArray(p['content'])) return invalido();
  return p['content'].map(fila => leerPagoObjeto(objeto(fila), clienteId));
}
export function leerPagoActual(json: string, clienteId: number, cobranzaId: number, pagoId: number) {
  const r = jsonExacto(json); if (entero(r['cobranzaId']) !== cobranzaId || entero(objeto(r['pago'])['pagoId']) !== pagoId) return invalido();
  return leerPagoObjeto(r, clienteId);
}
function leerPagoObjeto(r: Record<string, unknown>, clienteId: number) {
  if (entero(objeto(r['cliente'])['id']) !== clienteId) return invalido();
  const p = objeto(r['pago']), estado = texto(p['estado']); if (!['VIGENTE', 'REVERTIDO'].includes(estado)) return invalido();
  return { cobranzaId: entero(r['cobranzaId']), codigoPago: texto(p['codigoPago']), monto: decimal(p['monto']), estado, fechaPago: fecha(p['fechaPago']) };
}
