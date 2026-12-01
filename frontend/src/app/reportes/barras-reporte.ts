import { Component, computed, input, signal } from '@angular/core';
import { penExacto } from '../guias/operacion-guia.model';
import { DatoBarra, prepararBarras } from './barras-reporte.util';

@Component({
  selector: 'app-barras-reporte',
  template: `
    <figure [attr.aria-label]="titulo()">
      <figcaption><h3>{{ titulo() }}</h3><span>{{ fecha() }} · PEN</span></figcaption>
      @if (grafico(); as g) {
        @if (g.vacio) { <p class="vacio" role="status">No hay deuda pendiente para representar.</p> }
        @else {
          <div class="escala"><span>Importe pendiente · PEN</span><span>{{ pen(g.maximo) }}</span></div>
          <svg viewBox="0 0 640 240" role="group" [attr.aria-label]="titulo() + '. Importes pendientes en PEN'">
            <path d="M24 20H616 M24 110H616 M24 200H616" stroke="#e1e6ee" fill="none" />
            @for (b of g.barras; track $index; let i = $index) {
              <g tabindex="0" role="button" [attr.aria-pressed]="activo() === i" [attr.aria-label]="b.etiqueta + ': ' + pen(b.importe) + ', ' + fecha()"
                (click)="activo.set(i)" (keydown.enter)="activo.set(i)" (keydown.space)="$event.preventDefault(); activo.set(i)"
                (mouseenter)="activo.set(i)" (mouseleave)="activo.set(null)" (focus)="activo.set(i)" (blur)="activo.set(null)" (keydown.escape)="activo.set(null)">
                <title>{{ b.etiqueta }} · {{ fecha() }} · {{ pen(b.importe) }}</title>
                <rect [attr.x]="32 + i * 152" y="12" width="120" height="196" fill="transparent" />
                <rect class="barra" [class.activa]="activo() === i" [attr.x]="50 + i * 152" [attr.y]="200 - b.proporcion * 180"
                  width="84" [attr.height]="b.proporcion * 180" rx="8" [attr.fill]="colores[i % colores.length]" />
                <text [attr.x]="92 + i * 152" y="228" text-anchor="middle">{{ i + 1 }}</text>
              </g>
            }
          </svg>
          <span class="cero">Base: {{ pen('0.00') }}</span>
          <div class="lectura" role="status" aria-live="polite">
            @if (g.barras[activo() ?? -1]; as b) { <strong>{{ b.etiqueta }} · {{ pen(b.importe) }}</strong><span>{{ fecha() }}</span> }
            @else { <span>Pasa el cursor o usa Tab para consultar cada barra.</span> }
          </div>
          <ol class="leyenda">@for (b of g.barras; track $index; let i = $index) { <li><span class="punto" [style.background]="colores[i % colores.length]"></span><span>{{ i + 1 }}. {{ b.etiqueta }}</span></li> }</ol>
        }
        <details><summary>Ver importes del gráfico</summary><dl>@for (b of g.barras; track $index) { <div><dt>{{ b.etiqueta }}</dt><dd>{{ pen(b.importe) }}</dd></div> }</dl></details>
      } @else { <p role="alert">No se puede representar el gráfico: los importes no coinciden con el total del reporte.</p> }
    </figure>`,
  styleUrl: './barras-reporte.css',
})
export class BarrasReporte {
  readonly datos = input.required<readonly DatoBarra[]>();
  readonly total = input.required<string>();
  readonly titulo = input.required<string>();
  readonly fecha = input.required<string>();
  readonly activo = signal<number | null>(null);
  readonly colores = ['#376db0', '#56959e', '#b38a43', '#8575a7'];
  readonly pen = penExacto;
  readonly grafico = computed(() => {
    try { return prepararBarras(this.datos(), this.total()); } catch { return null; }
  });
}
