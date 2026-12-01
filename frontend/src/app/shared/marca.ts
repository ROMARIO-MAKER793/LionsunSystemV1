import { Component } from '@angular/core';

// Marca provisional: sustituir este componente por el recurso oficial.
@Component({
  selector: 'app-marca',
  template: `<svg viewBox="0 0 120 120" role="img" aria-label="León de Lionsun" fill="none">
    <path d="M60 5 82 13 101 33 114 60 103 87 83 108 60 116 37 108 17 87 6 60 19 33 38 13Z" stroke="currentColor" stroke-width="3"/>
    <path d="m30 32 15 5 15-10 15 10 15-5-3 25 5 16-16 25-16 10-16-10-16-25 5-16Z" fill="currentColor"/>
    <path d="m36 49 17 7-11 7Zm48 0-17 7 11 7ZM50 73h20L60 84Zm-5 13 15 7 15-7" fill="var(--marca-detalle, #0D1F46)" stroke="var(--marca-detalle, #0D1F46)" stroke-width="2"/>
  </svg>`,
  styles: ':host {display:block;width:5rem;height:5rem} svg {width:100%;height:100%}',
})
export class Marca {}
