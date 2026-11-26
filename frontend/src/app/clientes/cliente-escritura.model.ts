import type { ClienteDetalle } from './ficha-cliente.model';

export interface DatosCliente { nombre: string; documento: string | null; telefono: string | null; direccion: string | null }
export interface EdicionCliente extends DatosCliente { version: number; motivo: string }
export interface EstadoCliente { activo: boolean; version: number; motivo: string }
export interface ReciboCliente { contrato: number; operacionId: number; cliente: ClienteDetalle }
