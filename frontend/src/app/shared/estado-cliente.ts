import { Component, input } from '@angular/core';
import { Icono } from './icono';

@Component({
  selector: 'app-estado-cliente', imports: [Icono],
  template: `<span class="estado-cliente" [class.inactivo]="!activo()"><app-icono [nombre]="activo() ? 'verificado' : 'inactivo'" />{{ activo() ? 'Activo' : 'Inactivo' }}</span>`,
  styles: `:host{display:inline-flex}.estado-cliente{display:inline-flex;align-items:center;gap:.4rem;padding:.35rem .6rem;border-radius:2rem;background:#edf7f1;color:#286047;font-size:.8rem;font-weight:600;white-space:nowrap}.inactivo{color:var(--color-muted);background:var(--color-canvas)}app-icono{width:1rem;height:1rem}`,
})
export class EstadoCliente { readonly activo = input.required<boolean>(); }
