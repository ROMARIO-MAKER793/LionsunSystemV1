import { decimal, entero, fecha, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';
import { MetodoPago, metodosPago } from '../cobranzas/registro-cobranza.model';
import { Rango } from '../inicio/periodo';

export type VistaIngresos = 'MOVIMIENTOS' | 'METODO' | 'COBRADOR';
export interface FiltrosIngresos { clienteId: number | null; metodoPago: MetodoPago | null; cobradorId: number | null }
export interface ConsultaIngresos extends Rango, FiltrosIngresos { vista: VistaIngresos; page: number }
export interface Persona { id: number; nombre: string }
export interface TotalesIngresos { bruto: string; reversiones: string; neto: string; cantidadIngresos: number; cantidadReversiones: number }
export interface EventoIngreso {
  tipo: 'INGRESO_PAGO' | 'REVERSION_PAGO'; referenciaId: number; pagoId: number; codigoPago: string; cobranzaId: number;
  fechaEfectiva: string; fechaPagoOriginal: string; metodoPago: MetodoPago; cliente: Persona; cobrador: Persona; actor: Persona;
  operacionId: number; registradoEn: string; montoOriginal: string; importeNeto: string;
  estadoPagoActual: 'VIGENTE' | 'REVERTIDO'; referenciaExterna: string | null;
}
export interface GrupoIngreso { metodoPago: MetodoPago | null; cobrador: Persona | null; totales: TotalesIngresos }
export interface PaginaIngresos<T> { contenido: T[]; page: number; size: number; totalElementos: number; totalPaginas: number; hasNext: boolean }
interface BaseIngresos { periodo: Rango; filtros: FiltrosIngresos; totales: TotalesIngresos; consultadoEn: string; zonaNegocio: 'America/Lima' }
export type ReporteIngresos = BaseIngresos & (
  { vista: 'MOVIMIENTOS'; movimientos: PaginaIngresos<EventoIngreso> } |
  { vista: 'METODO' | 'COBRADOR'; grupos: PaginaIngresos<GrupoIngreso> }
);
const cantidad = (v: unknown) => entero(v, 0, Number.MAX_SAFE_INTEGER);
const idOpcional = (v: unknown) => v === null ? null : entero(v);
function metodo(v: unknown): MetodoPago {
  if (typeof v !== 'string' || !Object.hasOwn(metodosPago, v)) return invalido(); return v as MetodoPago;
}
function persona(v: unknown): Persona { const p = objeto(v); return { id: entero(p['id']), nombre: texto(p['nombre']) }; }
function totales(v: unknown): TotalesIngresos {
  const t = objeto(v); return { bruto: decimal(t['bruto']), reversiones: decimal(t['reversiones']), neto: decimal(t['neto'], true),
    cantidadIngresos: cantidad(t['cantidadIngresos']), cantidadReversiones: cantidad(t['cantidadReversiones']) };
}
function pagina<T>(v: unknown, page: number, leer: (v: unknown) => T): PaginaIngresos<T> {
  const p = objeto(v);
  if (entero(p['page'], 0) !== page || entero(p['size']) !== 20 || !Array.isArray(p['contenido']) || p['contenido'].length > 20 || typeof p['hasNext'] !== 'boolean') return invalido();
  return { contenido: p['contenido'].map(leer), page, size: 20, totalElementos: cantidad(p['totalElementos']), totalPaginas: cantidad(p['totalPaginas']), hasNext: p['hasNext'] };
}
function evento(v: unknown, c: ConsultaIngresos): EventoIngreso {
  const e = objeto(v), tipo = e['tipo'], estado = e['estadoPagoActual'];
  if (!['INGRESO_PAGO', 'REVERSION_PAGO'].includes(tipo as string) || !['VIGENTE', 'REVERTIDO'].includes(estado as string)) return invalido();
  const montoOriginal = decimal(e['montoOriginal']), importeNeto = decimal(e['importeNeto'], true);
  const fechaEfectiva = fecha(e['fechaEfectiva']), fechaPagoOriginal = fecha(e['fechaPagoOriginal']);
  if (montoOriginal === '0.00' || importeNeto !== (tipo === 'INGRESO_PAGO' ? montoOriginal : '-' + montoOriginal) ||
    fechaEfectiva < c.desde || fechaEfectiva > c.hasta ||
    (tipo === 'INGRESO_PAGO' ? fechaEfectiva !== fechaPagoOriginal : fechaPagoOriginal > fechaEfectiva || estado !== 'REVERTIDO')) return invalido();
  const cliente = persona(e['cliente']), cobrador = persona(e['cobrador']), metodoPago = metodo(e['metodoPago']);
  if ((c.clienteId !== null && c.clienteId !== cliente.id) || (c.cobradorId !== null && c.cobradorId !== cobrador.id) ||
    (c.metodoPago !== null && c.metodoPago !== metodoPago)) return invalido();
  return { tipo: tipo as EventoIngreso['tipo'], estadoPagoActual: estado as EventoIngreso['estadoPagoActual'], montoOriginal, importeNeto,
    fechaEfectiva, fechaPagoOriginal, cliente, cobrador, metodoPago, actor: persona(e['actor']), referenciaId: entero(e['referenciaId']),
    pagoId: entero(e['pagoId']), codigoPago: texto(e['codigoPago']), cobranzaId: entero(e['cobranzaId']), operacionId: entero(e['operacionId']),
    registradoEn: instante(e['registradoEn']), referenciaExterna: e['referenciaExterna'] === null ? null : texto(e['referenciaExterna']) };
}
export function leerIngresos(raw: string, c: ConsultaIngresos): ReporteIngresos {
  const r = jsonExacto(raw), p = objeto(r['periodo']), f = objeto(r['filtros']);
  const periodo = { desde: fecha(p['desde']), hasta: fecha(p['hasta']) };
  const filtros = { clienteId: idOpcional(f['clienteId']), cobradorId: idOpcional(f['cobradorId']), metodoPago: f['metodoPago'] === null ? null : metodo(f['metodoPago']) };
  if (periodo.desde !== c.desde || periodo.hasta !== c.hasta || filtros.clienteId !== c.clienteId || filtros.cobradorId !== c.cobradorId || filtros.metodoPago !== c.metodoPago || r['zonaNegocio'] !== 'America/Lima') return invalido();
  const base: BaseIngresos = { periodo, filtros, totales: totales(r['totales']), consultadoEn: instante(r['consultadoEn']), zonaNegocio: 'America/Lima' };
  if (c.vista === 'MOVIMIENTOS') return { ...base, vista: c.vista, movimientos: pagina(r['movimientos'], c.page, v => evento(v, c)) };
  if (r['agruparPor'] !== c.vista) return invalido();
  return { ...base, vista: c.vista, grupos: pagina(r['grupos'], c.page, v => {
    const g = objeto(v);
    const metodoPago = g['metodoPago'] === null ? null : metodo(g['metodoPago']);
    const cobrador = g['cobrador'] === null ? null : persona(g['cobrador']);
    if (c.vista === 'METODO' ? metodoPago === null || cobrador !== null || (c.metodoPago !== null && c.metodoPago !== metodoPago) :
      metodoPago !== null || cobrador === null || (c.cobradorId !== null && cobrador.id !== c.cobradorId)) return invalido();
    return { metodoPago, cobrador, totales: totales(g['totales']) };
  }) };
}
