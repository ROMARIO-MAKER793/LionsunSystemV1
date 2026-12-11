import type { GuiaDetalle } from './guia-detalle.model';

// Importe decimal exacto en memoria; se serializa como literal JSON numérico.
export interface RegistroGuia {
  clienteId: number; numeroGuia: string; fechaEntrega: string; cantidadDocenas: number;
  importeTotal: string; observaciones: string | null;
}
export interface LoteApertura { id: number; fechaCorte: string; estado: 'EN_CARGA' | 'CONCILIADO' }
export interface RegistroApertura {
  loteId: number; clienteId: number; numeroGuia: string; fechaEntrega: string; cantidadDocenas: number | null;
  vendedorId: number | null;
  referencia: string; motivo: string; observaciones: string | null; referenciaConciliacion: string | null;
  importeOriginal: string | null; pagoPrevio: string | null; saldoApertura: string;
}
export interface ReciboRegistroGuia { version: number; operacionId: number; guia: GuiaDetalle }
export function importeCanonico(valor: string, admiteCero = false): string | null {
  const texto = valor.trim();
  if (!/^[0-9]+(?:\.[0-9]{1,2})?$/.test(texto)) return null;
  const [entero, decimal = ''] = texto.split('.');
  const normalizado = entero.replace(/^0+(?=\d)/, '');
  const importe = `${normalizado}.${decimal.padEnd(2, '0')}`;
  return normalizado.length <= 17 && (admiteCero || /[1-9]/.test(importe)) ? importe : null;
}
export function jsonRegistroApertura(datos: RegistroApertura): string {
  const { importeOriginal, pagoPrevio, saldoApertura, ...campos } = datos;
  const original = importeOriginal === null ? 'null' : importeCanonico(importeOriginal);
  const pagado = pagoPrevio === null ? 'null' : importeCanonico(pagoPrevio, true);
  const saldo = importeCanonico(saldoApertura);
  if (original === null || pagado === null || saldo === null) throw new Error('Importe fuera de contrato');
  return JSON.stringify(campos).slice(0, -1) + `,"importeOriginal":${original},"pagoPrevio":${pagado},"saldoApertura":${saldo}}`;
}
export function jsonRegistroGuia(datos: RegistroGuia): string {
  const importe = importeCanonico(datos.importeTotal);
  if (!importe) throw new Error('Importe fuera de contrato');
  const { importeTotal: _importe, ...resto } = datos;
  // JSON.stringify protege los textos; solo el literal decimal validado se añade sin comillas.
  return JSON.stringify(resto).slice(0, -1) + ',"importeTotal":' + importe + '}';
}
