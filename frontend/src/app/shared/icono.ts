import { Component, input } from '@angular/core';

type NombreIcono = 'inicio' | 'clientes' | 'guias' | 'cobranzas' | 'reportes' | 'menu' | 'salir' | 'actualizar' | 'deuda' | 'suma' | 'buscar' | 'verificado' | 'inactivo' | 'editar' | 'volver' | 'calendario' | 'monedas';

// SVG decorativo: el nombre accesible lo proporciona siempre el texto del control.
@Component({
  selector: 'app-icono',
  template: `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path [attr.d]="trazos[nombre()]" /></svg>`,
  styles: ':host{display:inline-flex;width:1.4rem;height:1.4rem;flex-shrink:0}svg{width:100%;height:100%}',
})
export class Icono {
  readonly nombre = input.required<NombreIcono>();
  readonly trazos: Record<NombreIcono, string> = {
    monedas: 'M9 3a6 6 0 1 0 0 12A6 6 0 0 0 9 3ZM15 9a6 6 0 1 1-6 6M7 9h4M9 7v4M13 15h4M15 13v4',
    verificado: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M8 12l3 3 5-6',
    inactivo: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M8 12h8',
    editar: 'm15 4 5 5M4 20l5-1L21 7a2 2 0 0 0-5-5L4 14Zm0 0 5-1-5-5',
    volver: 'M20 12H4m6-6-6 6 6 6',
    calendario: 'M5 5h14v16H5ZM8 3v4m8-4v4M5 10h14m-10 4h2m2 0h2m-6 3h2',
    suma: 'M12 5v14M5 12h14',
    buscar: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14m5-2 5 5',
    inicio: 'm3 10 9-7 9 7M5 9v11h5v-6h4v6h5V9',
    clientes: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8m9 4a4 4 0 0 1 4 4v2M16 3a4 4 0 0 1 0 8',
    guias: 'M14 3H5v18h14V8Zm0 0v5h5M8 12h8m-8 4h6',
    cobranzas: 'M3 5h18v14H3ZM3 9h18m-5 5h2M6 14h3',
    reportes: 'M4 3v18h17M9 16v-5m5 5V6m5 10V9',
    menu: 'M4 6h16M4 12h16M4 18h16',
    salir: 'M9 4H4v16h5m6-13 5 5-5 5M9 12h11',
    actualizar: 'M20 7v5h-5M4 17v-5h5m-5 0a8 8 0 0 1 13.7-5.7L20 9M4 15l2.3 2.7A8 8 0 0 0 20 12',
    deuda: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18m3 5h-4a2 2 0 0 0 0 4h2a2 2 0 0 1 0 4H9m3-10v2m0 8v2',
  };
}
