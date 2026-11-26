import { Component, ElementRef, ViewChild, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Marca } from '../shared/marca';
import { finalize } from 'rxjs';

@Component({
  selector: 'app-layout', imports: [RouterLink, RouterOutlet, Marca, NgTemplateOutlet],
  templateUrl: './layout.html', styleUrl: './layout.css',
})
export class Layout {
  readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  readonly menuAbierto = signal(false);
  readonly saliendo = signal(false);
  readonly errorSalida = signal('');
  @ViewChild('panel', { static: true }) private panel!: ElementRef<HTMLDialogElement>;
  @ViewChild('abrir', { static: true }) private abrir!: ElementRef<HTMLButtonElement>;
  abrirMenu(): void { this.panel.nativeElement.showModal(); this.menuAbierto.set(true); }
  cerrarMenu(): void { this.panel.nativeElement.close(); }
  alCerrarMenu(): void { this.menuAbierto.set(false); this.abrir.nativeElement.focus(); }
  salir(): void {
    if (this.saliendo()) return;
    this.saliendo.set(true); this.errorSalida.set('');
    this.auth.cerrarSesion().pipe(finalize(() => this.saliendo.set(false))).subscribe({
      next: () => { void this.router.navigateByUrl('/login', { replaceUrl: true }); },
      error: () => this.errorSalida.set('No se pudo confirmar el cierre en el servidor. Vuelve a pulsar Cerrar sesión.'),
    });
  }
}
