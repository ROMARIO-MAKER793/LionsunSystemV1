import { decimal, entero, fecha, instante, invalido, jsonExacto, objeto, texto } from '../shared/json-exacto';

export const TRAMOS = ['DIAS_0_30', 'DIAS_31_60', 'DIAS_61_90', 'MAS_90'] as const;
export type Tramo = typeof TRAMOS[number];
export type Orden = 'ANTIGUEDAD' | 'DEUDA';
export const etiquetas: Record<Tramo, string> = {
  DIAS_0_30: '0–30 días', DIAS_31_60: '31–60 días', DIAS_61_90: '61–90 días', MAS_90: 'Más de 90 días',
};
export interface ImporteTramo { tramo: Tramo; importePendiente: string; cantidadGuiasPendientes: number }
export interface ClienteDeudor {
  clienteId: number; nombre: string; activo: boolean; deudaPendienteTotal: string;
  cantidadGuiasPendientes: number; creditoDisponible: string;
  fechaEntregaPendienteMasAntigua: string | null; diasAntiguedadMaxima: number | null; tramos: ImporteTramo[];
}
export interface Pagina<T> { contenido: T[]; page: number; size: number; totalElementos: number; totalPaginas: number; hasNext: boolean }
export interface Consulta { clienteId: number | null; orden: Orden; page: number }
export interface FechaConsulta { fechaConsulta: string; consultadoEn: string; zonaNegocio: 'America/Lima' }
export interface Deudas extends FechaConsulta {
  filtros: { clienteId: number | null }; orden: Orden;
  totales: { cantidadClientesDeudores: number; deudaPendienteTotal: string; cantidadGuiasPendientes: number;
    creditoDisponibleClientesDeudores: string; tramos: ImporteTramo[] };
  clientes: Pagina<ClienteDeudor>;
}
export interface GuiaPendiente {
  id: number; numeroGuia: string; fechaEntrega: string; cantidadDocenas: number | null;
  importeVigente: string; aplicadoNeto: string; saldoPendiente: string; diasAntiguedad: number; tramo: Tramo;
}
export interface GuiasPendientes extends FechaConsulta { resumenCliente: ClienteDeudor; guias: Pagina<GuiaPendiente> }
const cantidad = (v: unknown) => entero(v, 0, Number.MAX_SAFE_INTEGER);
function booleano(v: unknown): boolean { if (typeof v !== 'boolean') return invalido(); return v; }
function tramo(v: unknown): Tramo { if (!TRAMOS.includes(v as Tramo)) return invalido(); return v as Tramo; }
function tramos(v: unknown): ImporteTramo[] {
  if (!Array.isArray(v) || v.length !== TRAMOS.length) return invalido();
  return v.map((valor, i) => {
    const t = objeto(valor); if (t['tramo'] !== TRAMOS[i]) return invalido();
    return { tramo: tramo(t['tramo']), importePendiente: decimal(t['importePendiente']), cantidadGuiasPendientes: cantidad(t['cantidadGuiasPendientes']) };
  });
}
function cliente(v: unknown): ClienteDeudor {
  const c = objeto(v);
  return { clienteId: entero(c['clienteId']), nombre: texto(c['nombre']), activo: booleano(c['activo']),
    deudaPendienteTotal: decimal(c['deudaPendienteTotal']), cantidadGuiasPendientes: cantidad(c['cantidadGuiasPendientes']),
    creditoDisponible: decimal(c['creditoDisponible']),
    fechaEntregaPendienteMasAntigua: c['fechaEntregaPendienteMasAntigua'] === null ? null : fecha(c['fechaEntregaPendienteMasAntigua']),
    diasAntiguedadMaxima: c['diasAntiguedadMaxima'] === null ? null : cantidad(c['diasAntiguedadMaxima']), tramos: tramos(c['tramos']) };
}
function pagina<T>(v: unknown, page: number, leer: (v: unknown) => T): Pagina<T> {
  const p = objeto(v);
  if (entero(p['page'], 0) !== page || entero(p['size']) !== 20 || !Array.isArray(p['contenido']) || p['contenido'].length > 20) return invalido();
  return { contenido: p['contenido'].map(leer), page, size: 20, totalElementos: cantidad(p['totalElementos']),
    totalPaginas: cantidad(p['totalPaginas']), hasNext: booleano(p['hasNext']) };
}
function fechas(r: Record<string, unknown>): FechaConsulta {
  if (r['zonaNegocio'] !== 'America/Lima') return invalido();
  return { fechaConsulta: fecha(r['fechaConsulta']), consultadoEn: instante(r['consultadoEn']), zonaNegocio: 'America/Lima' };
}
export function leerDeudas(raw: string, consulta: Consulta): Deudas {
  const r = jsonExacto(raw), t = objeto(r['totales']), f = objeto(r['filtros']);
  const clienteId = f['clienteId'] === null ? null : entero(f['clienteId']);
  if (clienteId !== consulta.clienteId || r['orden'] !== consulta.orden) return invalido();
  const clientes = pagina(r['clientes'], consulta.page, cliente);
  if (clienteId !== null && clientes.contenido.some(c => c.clienteId !== clienteId)) return invalido();
  return { ...fechas(r), filtros: { clienteId }, orden: consulta.orden, clientes,
    totales: { cantidadClientesDeudores: cantidad(t['cantidadClientesDeudores']), deudaPendienteTotal: decimal(t['deudaPendienteTotal']),
      cantidadGuiasPendientes: cantidad(t['cantidadGuiasPendientes']), creditoDisponibleClientesDeudores: decimal(t['creditoDisponibleClientesDeudores']), tramos: tramos(t['tramos']) } };
}
export function leerGuias(raw: string, clienteId: number, page: number): GuiasPendientes {
  const r = jsonExacto(raw), resumenCliente = cliente(r['resumenCliente']);
  if (resumenCliente.clienteId !== clienteId) return invalido();
  return { ...fechas(r), resumenCliente, guias: pagina(r['guias'], page, v => {
    const g = objeto(v), numeroGuia = texto(g['numeroGuia']); if (!/^\d{6}$/.test(numeroGuia)) return invalido();
    return { id: entero(g['id']), numeroGuia, fechaEntrega: fecha(g['fechaEntrega']),
      cantidadDocenas: g['cantidadDocenas'] === null ? null : entero(g['cantidadDocenas']), importeVigente: decimal(g['importeVigente']),
      aplicadoNeto: decimal(g['aplicadoNeto']), saldoPendiente: decimal(g['saldoPendiente']), diasAntiguedad: cantidad(g['diasAntiguedad']), tramo: tramo(g['tramo']) };
  }) };
}
