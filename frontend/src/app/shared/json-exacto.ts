import { rangoValido } from '../inicio/periodo';

export function invalido(): never { throw new Error('Respuesta de operación inesperada'); }
export function objeto(v: unknown): Record<string, unknown> {
  if (!v || typeof v !== 'object' || Array.isArray(v)) return invalido();
  return v as Record<string, unknown>;
}
// Tokeniza strings y números JSON. Los importes nunca pasan por JSON.parse como Number.
// Los números se marcan para distinguirlos de strings enviados por un contrato incorrecto.
export function jsonExacto(texto: string): Record<string, unknown> {
  return objeto(JSON.parse(texto.replace(/"(?:[^"\\]|\\.)*"|-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?/g,
    (token, posicion: number) => {
      if (!token.startsWith('"')) return JSON.stringify({ numeroJson: token });
      // Un objeto recibido no puede hacerse pasar por un literal numérico marcado.
      if (JSON.parse(token) === 'numeroJson' && /^\s*:/.test(texto.slice(posicion + token.length))) return invalido();
      return token;
    })));
}
function lexema(v: unknown): string {
  const n = objeto(v)['numeroJson']; if (typeof n !== 'string') return invalido(); return n;
}
export function entero(v: unknown, minimo = 1, maximo = 2147483647): number {
  const texto = lexema(v); if (!/^\d+$/.test(texto)) return invalido();
  const numero = Number(texto); // Solo identificadores y versiones, nunca importes.
  if (!Number.isSafeInteger(numero) || numero < minimo || numero > maximo) return invalido(); return numero;
}
export function decimal(v: unknown, firmado = false): string {
  const texto = lexema(v); if (!/^-?\d+(?:\.\d+)?$/.test(texto)) return invalido();
  const negativo = texto.startsWith('-'); const [entero, fraccion = ''] = texto.replace(/^-/, '').split('.');
  const parte = entero.replace(/^0+(?=\d)/, ''), centavos = fraccion.replace(/0+$/, '');
  if (parte.length > 35 || centavos.length > 2 || (negativo && !firmado)) return invalido();
  const valor = `${parte}.${centavos.padEnd(2, '0')}`; return negativo && valor !== '0.00' ? `-${valor}` : valor;
}
export function texto(v: unknown): string { if (typeof v !== 'string') return invalido(); return v; }
export function fecha(v: unknown): string {
  const f = texto(v); if (!rangoValido({ desde: f, hasta: f })) return invalido(); return f;
}
export function instante(v: unknown): string {
  const f = texto(v); if (!/^\d{4}-\d{2}-\d{2}T.*Z$/.test(f) || !Number.isFinite(Date.parse(f))) return invalido(); return f;
}
