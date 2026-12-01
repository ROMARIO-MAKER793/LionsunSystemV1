import { Component, OnDestroy, computed, inject, signal } from '@angular/core';
import { Icono } from '../shared/icono';
import { BarrasReporte } from './barras-reporte';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription, finalize } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { penExacto } from '../guias/operacion-guia.model';
import { Consulta, Deudas, GuiasPendientes, Orden, etiquetas } from './deudas.model';
import { DeudasService } from './deudas.service';
import { ReportesNav } from './reportes-nav';

@Component({ selector: 'app-deudas', imports: [FormsModule, RouterLink, ReportesNav, Icono, BarrasReporte], templateUrl: './deudas.html', styleUrl: './deudas.css' })
export class ReporteDeudas implements OnDestroy {
  readonly api = inject(DeudasService);
  private readonly clientesApi = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  readonly pen = penExacto;
  readonly etiquetas = etiquetas;
  readonly reporte = signal<Deudas | null>(null);
  readonly barrasAntiguedad = computed(() => this.reporte()?.totales.tramos.map(t => ({ etiqueta: etiquetas[t.tramo], importe: t.importePendiente })) ?? []);
  readonly detalle = signal<GuiasPendientes | null>(null);
  readonly seleccionado = signal<Cliente | null>(null);
  readonly clientes = signal<Cliente[]>([]);
  readonly cargando = signal(false);
  readonly cargandoGuias = signal(false);
  readonly buscando = signal(false);
  readonly error = signal('');
  readonly errorGuias = signal('');
  readonly errorBusqueda = signal('');
  readonly busquedaRealizada = signal(false);
  readonly clienteDetalle = signal<{ clienteId: number; nombre: string } | null>(null);
  readonly siguienteBusqueda = signal(false);
  nombre = '';
  private nombreConsultado = '';
  orden: Orden = 'ANTIGUEDAD';
  page = 0;
  pageGuias = 0;
  pageBusqueda = 0;
  private consulta?: Subscription;
  private consultaGuias?: Subscription;
  private consultaClientes?: Subscription;
  private readonly cierre = this.auth.alCerrar.subscribe(() => this.limpiarEstado());
  constructor() { if (this.api.permitido()) this.actualizar(); }
  actualizar(page = this.page): void {
    if (!this.api.permitido()) return;
    this.consulta?.unsubscribe(); this.cerrarDetalle();
    this.page = page; this.reporte.set(null); this.error.set(''); this.cargando.set(true);
    const c: Consulta = { clienteId: this.seleccionado()?.id ?? null, orden: this.orden, page };
    this.consulta = this.api.deudas(c).pipe(finalize(() => this.cargando.set(false))).subscribe({
      next: r => this.reporte.set(r), error: e => this.error.set(this.mensaje(e)),
    });
  }
  cambiarOrden(): void { this.actualizar(0); }
  buscar(page = 0): void {
    if (!this.api.permitido()) return;
    this.consultaClientes?.unsubscribe(); this.clientes.set([]); this.errorBusqueda.set(''); this.siguienteBusqueda.set(false);
    const nombre = this.nombre.trim();
    if (!nombre) { this.busquedaRealizada.set(false); this.errorBusqueda.set('Escribe un nombre para buscar un cliente.'); return; }
    if (page === 0) this.nombreConsultado = nombre;
    this.pageBusqueda = page; this.buscando.set(true); this.busquedaRealizada.set(true);
    this.consultaClientes = this.clientesApi.listar({ nombre: this.nombreConsultado, dni: '', page, size: 20 })
      .pipe(finalize(() => this.buscando.set(false))).subscribe({ next: c => { this.clientes.set(c); this.siguienteBusqueda.set(c.length === 20); },
        error: e => this.errorBusqueda.set(this.mensaje(e)) });
  }
  cambiarNombre(): void {
    this.consultaClientes?.unsubscribe(); this.clientes.set([]); this.busquedaRealizada.set(false);
    this.siguienteBusqueda.set(false); this.pageBusqueda = 0; this.errorBusqueda.set('');
  }
  seleccionar(c: Cliente): void {
    this.consultaClientes?.unsubscribe(); this.seleccionado.set(c); this.clientes.set([]); this.busquedaRealizada.set(false);
    this.errorBusqueda.set(''); this.actualizar(0);
  }
  limpiar(): void {
    this.consultaClientes?.unsubscribe(); this.nombre = ''; this.nombreConsultado = ''; this.clientes.set([]); this.seleccionado.set(null);
    this.busquedaRealizada.set(false); this.errorBusqueda.set(''); this.siguienteBusqueda.set(false); this.pageBusqueda = 0;
    this.orden = 'ANTIGUEDAD'; this.actualizar(0);
  }
  verGuias(c: { clienteId: number; nombre: string }, page = 0): void {
    if (!this.api.permitido()) return;
    this.consultaGuias?.unsubscribe(); this.clienteDetalle.set(c); this.pageGuias = page;
    this.detalle.set(null); this.errorGuias.set(''); this.cargandoGuias.set(true);
    this.consultaGuias = this.api.guias(c.clienteId, page).pipe(finalize(() => this.cargandoGuias.set(false))).subscribe({
      next: d => this.detalle.set(d), error: e => this.errorGuias.set(this.mensaje(e)),
    });
  }
  cerrarDetalle(): void {
    this.consultaGuias?.unsubscribe(); this.detalle.set(null); this.clienteDetalle.set(null); this.errorGuias.set(''); this.pageGuias = 0;
  }
  private mensaje(e: unknown): string {
    const status = e instanceof HttpErrorResponse ? e.status : -1;
    if (status === 401) return 'Tu sesión expiró. Inicia sesión nuevamente.';
    if (status === 403) return 'No tienes permiso para consultar este reporte.';
    if (status === 404) return 'El cliente ya no está disponible.';
    if (status === 400) return 'El servidor rechazó los filtros. Limpia la consulta y vuelve a intentarlo.';
    if (status === 0) return 'No se pudo conectar. Comprueba la conexión y pulsa Actualizar.';
    if (status >= 500) return 'El reporte no está disponible en este momento. Puedes volver a consultar con Actualizar.';
    return 'No se pudo interpretar el reporte. Actualiza para consultar nuevamente.';
  }
  private limpiarEstado(): void {
    this.consulta?.unsubscribe(); this.consultaClientes?.unsubscribe(); this.cerrarDetalle();
    this.reporte.set(null); this.clientes.set([]); this.seleccionado.set(null); this.nombre = ''; this.nombreConsultado = '';
    this.error.set(''); this.errorBusqueda.set(''); this.busquedaRealizada.set(false); this.siguienteBusqueda.set(false);
    this.page = 0; this.pageBusqueda = 0; this.orden = 'ANTIGUEDAD';
  }
  ngOnDestroy(): void { this.limpiarEstado(); this.cierre.unsubscribe(); }
}
