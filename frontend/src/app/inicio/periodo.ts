export type Periodo = 'hoy' | 'ayer' | 'semana' | 'mes' | 'personalizado';
export interface Rango { desde: string; hasta: string }

export function fechaLima(ahora = new Date()): string {
  const partes = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Lima', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(ahora);
  const valor = (tipo: string) => partes.find(p => p.type === tipo)!.value;
  return `${valor('year')}-${valor('month')}-${valor('day')}`;
}
export function rangoPeriodo(periodo: Exclude<Periodo, 'personalizado'>, ahora = new Date()): Rango {
  const hoy = fechaLima(ahora);
  const mover = (dias: number) => {
    const fecha = new Date(`${hoy}T12:00:00Z`);
    fecha.setUTCDate(fecha.getUTCDate() + dias);
    return fecha.toISOString().slice(0, 10);
  };
  return periodo === 'ayer' ? { desde: mover(-1), hasta: mover(-1) } :
    { desde: periodo === 'semana' ? mover(-6) : periodo === 'mes' ? `${hoy.slice(0, 7)}-01` : hoy, hasta: hoy };
}
export function rangoValido(rango: Rango): boolean {
  const fecha = (v: string) => /^\d{4}-\d{2}-\d{2}$/.test(v) && Number.isFinite(Date.parse(v)) && new Date(v).toISOString().slice(0, 10) === v;
  return fecha(rango.desde) && fecha(rango.hasta) && rango.desde <= rango.hasta;
}
