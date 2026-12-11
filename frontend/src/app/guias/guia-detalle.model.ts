import type { GuiaCliente, AplicacionConsulta, CobranzaCliente } from '../clientes/ficha-cliente.model';

export interface GuiaDetalle extends GuiaCliente {
  vendedorId: number | null; cantidadDocenas: number | null; observaciones: string | null;
  origen: string; importeInicial: number | null; saldoInicial: number; version: number;
  aperturaHistorica?: { fechaCorte: string; pagoPrevioDocumentado: number | null };
  importesHistoricos?: {
    original: string | null; pagoPrevio: string | null; apertura: string; vigente: string; pendiente: string;
  };
  operacionAnulacionId: number | null; fechaAnulacion: string | null;
}
export interface AplicacionesCobranza { cobranza: CobranzaCliente; aplicaciones: AplicacionConsulta[] }
export interface PaginaAplicaciones { contenido: AplicacionesCobranza[]; page: number; hasNext: boolean }
export interface AjusteGuia {
  ajusteId: number; tipo: string; guiaId: number; numeroGuia: string; monto: number;
  variacionObligacion: number; fechaEfectiva: string; operacionId: number; tipoOperacion: string;
  secuencia: number; actor: { id: number; nombre: string }; registradoEn: string; motivo: string | null;
}
export interface HistorialGuia {
  clienteId: number; filtros: { guiaId: number };
  movimientos: { contenido: AjusteGuia[]; page: number; size: number; totalElementos: number; totalPaginas: number; hasNext: boolean };
  consultadoEn: string; zonaNegocio: string;
}
