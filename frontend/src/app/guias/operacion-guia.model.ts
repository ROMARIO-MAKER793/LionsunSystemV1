import type { GuiaDetalle } from './guia-detalle.model';
import { importeCanonico } from './registro-guia.model';
import { invalido, objeto, jsonExacto, entero, decimal, texto, fecha, instante } from '../shared/json-exacto';

export type TipoOperacionGuia = 'importe' | 'anulacion';
export type GuiaFinanciera = Omit<GuiaDetalle, 'importeInicial' | 'saldoInicial' | 'importeVigente' | 'saldoPendiente'> & {
  importeInicial: string | null; saldoInicial: string; importeVigente: string; saldoPendiente: string;
};
export interface ComandoGuia { version: number; motivo: string; nuevoImporte?: string }
export interface CompensacionGuia { compensacionId: number; aplicacionId: number; pagoId: number; monto: string }
export interface ResultadoGuia {
  tipo: TipoOperacionGuia; guiaId: number; operacionId: number; contrato: number; versionGuia: number;
  importes: { etiqueta: string; valor: string }[]; compensaciones: CompensacionGuia[];
  creditoLiberado: string | null; fechaEfectiva: string | null; registradoEn: string | null;
}

function guiaDesdeObjeto(g: Record<string, unknown>): GuiaFinanciera {
  const estado = texto(g['estado']), numero = texto(g['numeroGuia']);
  if (!['VIGENTE', 'ANULADA'].includes(estado) || !/^[0-9]{6}$/.test(numero)) return invalido();
  return { id: entero(g['id']), clienteId: entero(g['clienteId']), numeroGuia: numero, estado,
    vendedorId: g['vendedorId'] === null ? null : entero(g['vendedorId']),
    cantidadDocenas: g['cantidadDocenas'] === null ? null : entero(g['cantidadDocenas']),
    fechaEntrega: fecha(g['fechaEntrega']), observaciones: g['observaciones'] === null ? null : texto(g['observaciones']),
    origen: texto(g['origen']), version: entero(g['version'], 0, Number.MAX_SAFE_INTEGER),
    importeInicial: g['origen'] === 'HISTORICA' && g['importeInicial'] === null ? null : decimal(g['importeInicial']), saldoInicial: decimal(g['saldoInicial']),
    importeVigente: decimal(g['importeVigente']), saldoPendiente: decimal(g['saldoPendiente']),
    operacionAnulacionId: g['operacionAnulacionId'] === null ? null : entero(g['operacionAnulacionId']),
    fechaAnulacion: g['fechaAnulacion'] === null ? null : fecha(g['fechaAnulacion']) };
}
export function leerGuiaFinanciera(json: string): GuiaFinanciera { return guiaDesdeObjeto(jsonExacto(json)); }
export function penExacto(valor: string): string {
  const [entero, centavos] = valor.split('.'); return `S/ ${entero.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}.${centavos}`;
}
export function jsonComandoGuia(tipo: TipoOperacionGuia, comando: Readonly<ComandoGuia>): string {
  if (!Number.isSafeInteger(comando.version) || comando.version < 0 || !comando.motivo.trim() || comando.motivo.length > 1000) return invalido();
  const comun = JSON.stringify({ version: comando.version, motivo: comando.motivo });
  if (tipo === 'anulacion') return comun;
  const importe = importeCanonico(comando.nuevoImporte ?? ''); if (!importe) return invalido();
  return comun.slice(0, -1) + ',"nuevoImporte":' + importe + '}';
}
function compensaciones(v: unknown): CompensacionGuia[] {
  if (!Array.isArray(v)) return invalido();
  const ids = new Set<number>();
  return v.map(fila => {
    const c = objeto(fila), id = entero(c['compensacionId']), monto = decimal(c['monto']);
    if (ids.has(id) || monto === '0.00') return invalido(); ids.add(id);
    return { compensacionId: id, aplicacionId: entero(c['aplicacionId']), pagoId: entero(c['pagoId']), monto };
  });
}
export function leerReciboGuia(json: string, tipo: TipoOperacionGuia, base: GuiaFinanciera, comando: Readonly<ComandoGuia>, actorId: number): ResultadoGuia {
  const r = jsonExacto(json), contrato = entero(r['version']), operacionId = entero(r['operacionId']);
  const resultado: ResultadoGuia = { tipo, guiaId: base.id, operacionId, contrato, versionGuia: 0,
    importes: [], compensaciones: [], creditoLiberado: null, fechaEfectiva: null, registradoEn: null };
  if (tipo === 'importe') {
    if (contrato !== 1 && contrato !== 2) return invalido();
    const g = guiaDesdeObjeto(objeto(r['guia']));
    if (g.id !== base.id || g.numeroGuia !== base.numeroGuia || g.clienteId !== base.clienteId || g.vendedorId !== base.vendedorId ||
        g.version <= comando.version || g.estado !== 'VIGENTE' || g.operacionAnulacionId !== null ||
        g.importeVigente !== importeCanonico(comando.nuevoImporte ?? '') || g.fechaEntrega !== base.fechaEntrega ||
        g.cantidadDocenas !== base.cantidadDocenas || g.observaciones !== base.observaciones) return invalido();
    resultado.versionGuia = g.version;
    resultado.importes = [{ etiqueta: 'Importe confirmado', valor: g.importeVigente }, { etiqueta: 'Saldo de guía tras la operación', valor: g.saldoPendiente }];
    if (contrato === 1) return resultado;
    if (entero(r['clienteId']) !== base.clienteId || entero(r['actorId']) !== actorId || texto(r['motivo']) !== comando.motivo ||
        entero(r['versionGuia'], 0, Number.MAX_SAFE_INTEGER) !== g.version || decimal(r['nuevoImporte']) !== g.importeVigente ||
        decimal(r['importeAnterior']) !== base.importeVigente || decimal(r['saldoPendienteFinal']) !== g.saldoPendiente) return invalido();
    entero(r['ajusteId']);
    resultado.importes.unshift({ etiqueta: 'Importe anterior', valor: decimal(r['importeAnterior']) });
    resultado.importes.push({ etiqueta: 'Variación de importe', valor: decimal(r['diferencia'], true) },
      { etiqueta: 'Aplicado antes de la operación', valor: decimal(r['aplicadoAnterior']) },
      { etiqueta: 'Aplicado después de la operación', valor: decimal(r['aplicadoFinal']) });
  } else {
    if (contrato !== 1 || entero(r['guiaId']) !== base.id || entero(r['clienteId']) !== base.clienteId || texto(r['numeroGuia']) !== base.numeroGuia ||
        entero(r['actorId']) !== actorId || texto(r['motivo']) !== comando.motivo ||
        entero(r['versionAnterior'], 0, Number.MAX_SAFE_INTEGER) !== comando.version ||
        decimal(r['obligacionFinal']) !== '0.00' || decimal(r['saldoFinal']) !== '0.00' ||
        decimal(r['obligacionAnterior']) !== base.importeVigente || decimal(r['importeAjuste']) !== base.importeVigente) return invalido();
    entero(r['ajusteId']); resultado.versionGuia = entero(r['versionFinal'], 0, Number.MAX_SAFE_INTEGER);
    if (resultado.versionGuia <= comando.version) return invalido();
    resultado.importes = [{ etiqueta: 'Obligación anterior', valor: decimal(r['obligacionAnterior']) },
      { etiqueta: 'Obligación final', valor: decimal(r['obligacionFinal']) }, { etiqueta: 'Saldo final', valor: decimal(r['saldoFinal']) }];
  }
  resultado.compensaciones = compensaciones(r['compensaciones']); // Conservar orden del servidor.
  resultado.creditoLiberado = decimal(r['creditoLiberado']);
  resultado.fechaEfectiva = fecha(r['fechaEfectiva']); resultado.registradoEn = instante(r['registradoEn']);
  return resultado;
}
