import { Component, ElementRef, ViewChild, computed, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Marca } from '../shared/marca';
import { Icono } from '../shared/icono';
import { filter, finalize, map, startWith } from 'rxjs';
import { toSignal } from '@angular/core/rxjs-interop';

@Component({
  selector: 'app-layout', imports: [RouterLink, RouterLinkActive, RouterOutlet, Marca, Icono, NgTemplateOutlet],
  templateUrl: './layout.html', styleUrl: './layout.css',
})
export class Layout {
  readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  readonly titulo = toSignal(this.router.events.pipe(filter(e => e instanceof NavigationEnd),
    map(() => this.router.url === '/app/guias/nueva' ? 'Nueva guía' : /^\/app\/guias\/\d+\/importe$/.test(this.router.url) ? 'Corregir importe' : /^\/app\/guias\/\d+\/anular$/.test(this.router.url) ? 'Anular guía' : /^\/app\/guias\/\d+\/corregir$/.test(this.router.url) ? 'Corregir datos' : this.router.url.startsWith('/app/guias/') ? 'Detalle de guía' : this.router.url.startsWith('/app/guias') ? 'Guías' : this.router.url === '/app/clientes/nuevo' ? 'Nuevo cliente' :
      /^\/app\/clientes\/\d+\/editar$/.test(this.router.url) ? 'Editar cliente' :
      /^\/app\/clientes\/\d+\/estado$/.test(this.router.url) ? 'Estado del cliente' :
      this.router.url.startsWith('/app/clientes/') ? 'Ficha de cliente' :
      this.router.url.startsWith('/app/clientes') ? 'Clientes' : this.router.url === '/app/cobranzas/nueva' ? 'Nueva cobranza' : this.router.url.startsWith('/app/cobranzas') ? 'Cobranzas' : this.router.url.startsWith('/app/reportes') ? 'Reportes' : 'Inicio'), startWith('Inicio')));
  readonly esInicio = computed(() => this.titulo() === 'Inicio');
  readonly esListadoClientes = computed(() => this.titulo() === 'Clientes');
  readonly esFichaCliente = computed(() => this.titulo() === 'Ficha de cliente');
  readonly esVistaGuias = computed(() => ['Guías', 'Nueva guía', 'Detalle de guía'].includes(this.titulo() ?? ''));
  esVistaCobranzas(): boolean { return /^\/app\/cobranzas(?:\/(?:nueva|aplicar-credito))?$/.test(this.router.url.split('?')[0]); }
  esVistaReportes(): boolean { return /^\/app\/reportes(?:\/(?:ingresos|movimientos|body-secret))?$/.test(this.router.url.split('?')[0]); }
  readonly menuAbierto = signal(false);
  readonly saliendo = signal(false);
  readonly errorSalida = signal('');
  @ViewChild('panel', { static: true }) private panel!: ElementRef<HTMLDialogElement>;
  @ViewChild('abrir', { static: true }) private abrir!: ElementRef<HTMLButtonElement>;
  abrirMenu(): void { this.panel.nativeElement.showModal(); this.menuAbierto.set(true); }
  cerrarMenu(): void { this.panel.nativeElement.close(); }
  alCerrarMenu(): void {
    // El evento nativo close puede llegar después de que el usuario haya vuelto a abrir el panel.
    if (this.panel.nativeElement.open) return;
    this.menuAbierto.set(false); this.abrir.nativeElement.focus();
  }
  salir(): void {
    if (this.saliendo()) return;
    this.saliendo.set(true); this.errorSalida.set('');
    this.auth.cerrarSesion().pipe(finalize(() => this.saliendo.set(false))).subscribe({
      next: () => { void this.router.navigateByUrl('/login', { replaceUrl: true }); },
      error: () => this.errorSalida.set('No se pudo confirmar el cierre en el servidor. Vuelve a pulsar Cerrar sesión.'),
    });
  }
}
