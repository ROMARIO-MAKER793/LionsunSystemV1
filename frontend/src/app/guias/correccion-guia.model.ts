import type { GuiaDetalle } from './guia-detalle.model';

export interface CorreccionGuia {
  version: number;
  motivo: string;
  cantidadDocenas?: number;
  fechaEntrega?: string;
  observaciones?: string | null;
}
export interface ReciboCorreccionGuia { version: number; operacionId: number; guia: GuiaDetalle }

// Solo campos distintos de la lectura base. Ausencia conserva; null limpia observaciones.
export function cambiosGuia(base: GuiaDetalle, valor: { cantidadDocenas: string; fechaEntrega: string; observaciones: string }): Omit<CorreccionGuia, 'version' | 'motivo'> {
  const cambios: Omit<CorreccionGuia, 'version' | 'motivo'> = {};
  const docenas = valor.cantidadDocenas === '' ? null : Number(valor.cantidadDocenas);
  if (docenas !== base.cantidadDocenas && docenas !== null) cambios.cantidadDocenas = docenas;
  if (valor.fechaEntrega !== base.fechaEntrega) cambios.fechaEntrega = valor.fechaEntrega;
  const observaciones = valor.observaciones.trim() || null;
  if (observaciones !== base.observaciones) cambios.observaciones = observaciones;
  return cambios;
}
