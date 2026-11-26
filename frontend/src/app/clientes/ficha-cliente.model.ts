import type { Cliente } from './clientes.service';

// Proyecciones de contratos reales. Los importes se presentan sin recalcular saldos.
export interface ClienteDetalle extends Cliente {
  telefono: string | null; direccion: string | null; version: number;
  creadoEn: string; actualizadoEn: string | null;
}
export interface UltimoPago {
  pagoId: number; codigoPago: string; cobranzaId: number; monto: number;
  metodoPago: string; fechaPago: string; operacionId: number; registradoEn: string;
}
export interface EstadoCuenta {
  cliente: { id: number; nombre: string }; deudaPendienteTotal: number;
  cantidadGuiasPendientes: number; importeVigenteTotal: number; totalAplicado: number;
  ultimoPago: UltimoPago | null; creditoDisponible: number;
}
export interface Pagina<T> { content: T[]; page: number; size: number; hasNext: boolean }
export interface GuiaCliente {
  id: number; numeroGuia: string; clienteId: number; fechaEntrega: string;
  importeVigente: number; saldoPendiente: number; estado: string;
}
export interface AplicacionConsulta {
  aplicacionId: number; guiaId: number; numeroGuia: string; importeAplicado: number;
  fechaAplicacion: string; operacionId: number; origen: string; tipoOperacion: string;
  importeNeto: number;
  registradoEn?: string; actorId?: number;
  compensaciones: { compensacionId: number; importe: number; fechaEfectiva: string; registradoEn?: string; operacionId?: number; actorId?: number }[];
}
export interface CobranzaCliente {
  cobranzaId: number; cliente: { id: number; nombre: string };
  responsable: { id: number; nombre: string }; registradoEn: string;
  pago: {
    pagoId: number; codigoPago: string; monto: number; metodoPago: string; fechaPago: string;
    aplicaciones: AplicacionConsulta[]; estado: string;
    reversion: { reversionId: number; motivo: string; fechaEfectiva: string; actorNombre: string; registradoEn?: string; operacionId?: number } | null;
  };
}
export interface FuenteCredito {
  pagoId: number; codigoPago: string; cobranzaId: number; fechaPago: string;
  montoOriginal: number; aplicadoNeto: number; disponible: number;
}
export interface CreditoCliente extends Pagina<FuenteCredito> {
  clienteId: number; creditoDisponibleTotal: number;
}
export interface MovimientoCredito {
  tipo: string; referenciaId: number; pagoId: number; codigoPago: string;
  cobranzaId: number; guiaId: number | null; aplicacionId: number | null;
  operacionId: number; tipoOperacion: string; fechaEfectiva: string;
  registradoEn: string; importe: number;
}
export interface MovimientosCredito extends Pagina<MovimientoCredito> { clienteId: number }
