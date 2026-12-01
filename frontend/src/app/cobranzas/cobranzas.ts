import { Component, DestroyRef, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icono } from '../shared/icono';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { CobranzaCliente } from '../clientes/ficha-cliente.model';

@Component({ selector: 'app-cobranzas', imports: [FormsModule, CurrencyPipe, DatePipe, RouterLink, Icono],
  templateUrl: './cobranzas.html', styleUrl: './cobranzas.css' })
export class Cobranzas {
  private readonly api = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private busqueda?: Subscription;
  private lectura?: Subscription;
  private claveBusqueda = '';
  private claveLectura = '';
  nombre = '';
  readonly nombreAplicado = signal('');
  readonly clientes = signal<Cliente[]>([]);
  readonly buscando = signal(false);
  readonly buscado = signal(false);
  readonly errorClientes = signal('');
  readonly paginaClientes = signal(0);
  readonly cliente = signal<Cliente | null>(null);
  readonly filas = signal<CobranzaCliente[]>([]);
  readonly cargando = signal(false);
  readonly consultado = signal(false);
  readonly error = signal('');
  readonly page = signal(0);
  readonly hasNext = signal(false);
  readonly metodos: Record<string, string> = { EFECTIVO: 'Efectivo', YAPE: 'Yape', PLIN: 'Plin', TRANSFERENCIA_BCP: 'Transferencia BCP' };
  puedeRegistrar(): boolean { return this.auth.estaAutenticado() && ['ADMINISTRADOR', 'VENDEDOR'].includes(this.auth.usuario()?.rol ?? ''); }
  puedeRevertir(): boolean { return this.auth.estaAutenticado() && this.auth.usuario()?.rol === 'ADMINISTRADOR'; }
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelar());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => { this.limpiar(); this.error.set('La sesión terminó. Inicia sesión nuevamente.'); });
  }
  private cancelar(): void { this.busqueda?.unsubscribe(); this.lectura?.unsubscribe(); }
  private limpiarPagos(): void {
    this.lectura?.unsubscribe(); this.claveLectura = ''; this.cliente.set(null); this.filas.set([]);
    this.cargando.set(false); this.consultado.set(false); this.error.set(''); this.page.set(0); this.hasNext.set(false);
  }
  limpiar(): void {
    this.cancelar(); this.limpiarPagos(); this.claveBusqueda = ''; this.nombre = ''; this.nombreAplicado.set('');
    this.clientes.set([]); this.buscando.set(false); this.buscado.set(false); this.errorClientes.set(''); this.paginaClientes.set(0);
  }
  buscar(page = 0, forzar = false, aplicado = false): void {
    if (!this.auth.estaAutenticado()) return;
    const nombre = aplicado ? this.nombreAplicado() : this.nombre.trim();
    if (!nombre) { this.errorClientes.set('Escribe el nombre o parte del nombre de un cliente.'); return; }
    const clave = `${nombre}/${page}`; if (!forzar && clave === this.claveBusqueda) return;
    this.busqueda?.unsubscribe(); this.limpiarPagos(); this.claveBusqueda = clave; this.nombreAplicado.set(nombre); this.paginaClientes.set(page);
    this.buscando.set(true); this.buscado.set(false); this.errorClientes.set(''); this.clientes.set([]);
    this.busqueda = this.api.listar({ nombre, dni: '', page, size: 20 }).subscribe({
      next: clientes => { this.clientes.set(clientes); this.buscando.set(false); this.buscado.set(true); },
      error: e => { if (!this.auth.estaAutenticado()) return; this.claveBusqueda = ''; this.buscando.set(false); this.errorClientes.set(this.mensaje(e)); },
    });
  }
  cambiarPaginaClientes(delta: number): void {
    const page = this.paginaClientes() + delta;
    if (page < 0 || this.buscando() || this.errorClientes() || (delta > 0 && this.clientes().length < 20)) return;
    this.buscar(page, false, true);
  }
  seleccionar(cliente: Cliente): void {
    if (!this.auth.estaAutenticado()) return;
    if (this.cliente()?.id !== cliente.id) this.limpiarPagos();
    this.cliente.set(cliente); this.cargar();
  }
  cargar(forzar = false): void {
    const c = this.cliente(); if (!c || !this.auth.estaAutenticado()) return;
    const clave = `${c.id}/${this.page()}`;
    if (clave === this.claveLectura && (!forzar || this.cargando())) return;
    this.lectura?.unsubscribe(); this.claveLectura = clave; this.cargando.set(true); this.consultado.set(false); this.error.set(''); this.filas.set([]); this.hasNext.set(false);
    this.lectura = this.api.cobranzas(c.id, this.page()).subscribe({
      next: p => {
        if (!p || p.page !== this.page() || p.size !== 20 || typeof p.hasNext !== 'boolean' || !Array.isArray(p.content) || p.content.length > 20 ||
            !p.content.every(f => f.cliente?.id === c.id && Number.isInteger(f.cobranzaId) && f.pago && Number.isInteger(f.pago.pagoId) &&
              typeof f.pago.monto === 'number' && Number.isFinite(f.pago.monto) && f.pago.monto > 0 && !!this.metodos[f.pago.metodoPago] &&
              ['VIGENTE', 'REVERTIDO'].includes(f.pago.estado) && /^\d{4}-\d{2}-\d{2}$/.test(f.pago.fechaPago) &&
              Array.isArray(f.pago.aplicaciones) && (f.pago.estado === 'REVERTIDO' ? !!f.pago.reversion : f.pago.reversion === null))) {
          this.claveLectura = ''; this.cargando.set(false); this.error.set('No se pudo interpretar la página de cobranzas. Puedes reintentar.'); return;
        }
        this.filas.set(p.content); this.hasNext.set(p.hasNext); this.cargando.set(false); this.consultado.set(true);
      },
      error: e => { if (!this.auth.estaAutenticado()) return; this.claveLectura = ''; this.cargando.set(false); this.error.set(this.mensaje(e)); },
    });
  }
  pagina(delta: number): void {
    const page = this.page() + delta;
    if (page < 0 || this.cargando() || this.error() || !this.consultado() || (delta > 0 && !this.hasNext())) return;
    this.page.set(page); this.cargar();
  }
  private mensaje(e: unknown): string {
    const status = e instanceof HttpErrorResponse ? e.status : -1;
    return status === 401 ? 'La sesión venció. Inicia sesión nuevamente.' : status === 403 ? 'No tienes permiso para esta consulta.' :
      status === 404 ? 'El cliente ya no está disponible.' : 'No se pudo consultar la información. Puedes reintentar.';
  }
}
