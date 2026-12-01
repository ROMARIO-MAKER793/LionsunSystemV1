// Pruebas puras sin Angular, navegador ni SQL. Node 22 con --experimental-strip-types.
import assert from 'node:assert/strict';
import { prepararBarras } from '../frontend/src/app/reportes/barras-reporte.util.ts';
const dato=(importe,etiqueta='Tramo')=>({etiqueta,importe});
const pruebas=[
 ['decimales exactos',()=>assert.equal(prepararBarras([dato('0.10'),dato('0.20')],'0.30').barras[0].proporcion,.5)],
 ['cuatro tramos',()=>assert.deepEqual(prepararBarras(['10.00','20.00','30.00','40.00'].map(dato),'100.00').barras.map(b=>b.proporcion),[.25,.5,.75,1])],
 ['miembro sin deuda',()=>assert.equal(prepararBarras([dato('0.00'),dato('10.00')],'10.00').barras[0].proporcion,0)],
 ['sin deuda',()=>assert.equal(prepararBarras([dato('0.00')],'0.00').vacio,true)],
 ['inconsistencia rechazada',()=>assert.throws(()=>prepararBarras([dato('0.10')],'0.20'))],
 ['negativo rechazado',()=>assert.throws(()=>prepararBarras([dato('-0.10')],'-0.10'))],
 ['no redondear',()=>assert.throws(()=>prepararBarras([dato('0.101')],'0.10'))],
 ['importe enorme conservado',()=>assert.equal(prepararBarras([dato('99999999999999999.99'),dato('0.01')],'100000000000000000.00').barras[0].importe,'99999999999999999.99')],
 ['suma exacta por encima de Number seguro',()=>assert.throws(()=>prepararBarras([dato('99999999999999999.99'),dato('0.01')],'99999999999999999.99'))],
 ['sin mutación',()=>{const d=[dato('2.00'),dato('1.00')],antes=JSON.stringify(d);prepararBarras(d,'3.00');assert.equal(JSON.stringify(d),antes);}],
];
for(const[nombre,ejecutar]of pruebas){ejecutar();console.log('OK: '+nombre);}
console.log(`${pruebas.length}/${pruebas.length} pruebas puras aprobadas`);
