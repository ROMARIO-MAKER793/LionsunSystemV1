export interface DatoBarra { etiqueta: string; importe: string }

// Los importes permanecen exactos. Solo la proporción geométrica pasa a Number.
export function prepararBarras(datos: readonly DatoBarra[], total: string) {
  const centimos = (v: string) => {
    if (!/^\d+\.\d{2}$/.test(v)) throw new Error('Importe no representable');
    return BigInt(v.replace('.', ''));
  };
  const importes = datos.map(d => centimos(d.importe));
  if (importes.reduce((s, v) => s + v, 0n) !== centimos(total)) throw new Error('Total inconsistente');
  const maximo = importes.reduce((m, v) => v > m ? v : m, 0n);
  return { vacio: maximo === 0n, maximo: datos[importes.indexOf(maximo)]?.importe ?? '0.00',
    barras: datos.map((d, i) => ({ ...d, proporcion: maximo === 0n ? 0 : Number(importes[i] * 1000000n / maximo) / 1000000 })) };
}
