import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { Icono } from '../shared/icono';
import { BarrasReporte } from './barras-reporte';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize, takeUntil } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { penExacto } from '../guias/operacion-guia.model';
import { ReportesNav } from './reportes-nav';
import { BodySecretService, ResumenBodySecret } from './body-secret.service';

@Component({
  selector: 'app-body-secret', imports: [RouterLink, ReportesNav, DatePipe, Icono, BarrasReporte],
  templateUrl: './body-secret.html', styleUrls: ['./deudas.css', './body-secret.css'],
})
export class BodySecret {
  readonly api = inject(BodySecretService);
  private readonly auth = inject(AutenticacionService);
  private readonly destroyRef = inject(DestroyRef);
  readonly resumen = signal<ResumenBodySecret | null>(null);
  readonly barrasEmpresas = computed(() => this.resumen()?.empresas.map(e => ({ etiqueta: e.razonSocial, importe: e.deudaPendiente })) ?? []);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly pen = penExacto;
  constructor() {
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => { this.resumen.set(null); this.error.set(''); });
    if (this.api.permitido()) this.actualizar();
  }
  actualizar(): void {
    if (this.cargando() || !this.api.permitido()) return;
    this.resumen.set(null); this.error.set(''); this.cargando.set(true);
    this.api.consultar().pipe(takeUntil(this.auth.alCerrar), takeUntilDestroyed(this.destroyRef), finalize(() => this.cargando.set(false))).subscribe({
      next: datos => this.resumen.set(datos),
      error: (e: unknown) => {
        let codigo: unknown;
        if (e instanceof HttpErrorResponse && e.status === 503 && typeof e.error === 'string') {
          try { codigo = JSON.parse(e.error)?.codigo; } catch { /* Mensaje seguro para errores no estructurados. */ }
        }
        this.error.set(codigo === 'BODY_SECRET_NO_HABILITADO' ? 'La consulta de Body Secret no está habilitada. Solicita al responsable revisar la configuración.' :
          codigo === 'BODY_SECRET_CONFIGURACION_INVALIDA' ? 'No se pudo verificar la identidad de las cuatro empresas. Solicita al responsable revisar la configuración. No se muestra un total parcial.' :
          'No se pudo consultar el resumen completo. Inténtalo nuevamente o avisa al responsable.');
      },
    });
  }
}
