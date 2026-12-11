import { Component, DestroyRef, WritableSignal, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe, NgTemplateOutlet } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable, Subscription, distinctUntilChanged, map } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ClientesService, Cliente } from '../clientes/clientes.service';
import { CreditoCliente } from '../clientes/ficha-cliente.model';
import { GuiasService } from './guias.service';
import { Icono } from '../shared/icono';
import { GuiaDetalle, HistorialGuia, PaginaAplicaciones } from './guia-detalle.model';
import { OperacionesGuiaService } from './operaciones-guia.service';
import { ResultadoGuia, TipoOperacionGuia, penExacto } from './operacion-guia.model';

interface Estado<T> { dato: T | null; cargando: boolean; error: string; codigo: number }
type Seccion = 'guia' | 'cliente' | 'credito' | 'aplicaciones' | 'historial';
const inicial = <T>(): Estado<T> => ({ dato: null, cargando: false, error: '', codigo: 0 });
@Component({ selector: 'app-guia-detalle', imports: [CurrencyPipe, DatePipe, RouterLink, NgTemplateOutlet, Icono],
  templateUrl: './guia-detalle.html', styleUrl: './guia-detalle.css' })
export class DetalleGuia {
  private readonly api = inject(GuiasService);
  private readonly operaciones = inject(OperacionesGuiaService);
  readonly resultadoOperacion = signal<ResultadoGuia | null>(null);
  readonly pen = penExacto;
  private readonly clientesApi = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private readonly peticiones = new Map<Seccion, Subscription>();
  readonly id = signal<number | null>(null);
  readonly aviso = signal('');
  readonly confirmacion = signal('');
  readonly guia = signal(inicial<GuiaDetalle>());
  readonly cliente = signal(inicial<Cliente>());
  readonly credito = signal(inicial<CreditoCliente>());
  readonly aplicaciones = signal(inicial<PaginaAplicaciones>());
  readonly historial = signal(inicial<HistorialGuia>());
  readonly paginas = { aplicaciones: 0, historial: 0 };
  readonly metodos: Record<string, string> = { EFECTIVO: 'Efectivo', YAPE: 'Yape', PLIN: 'Plin', TRANSFERENCIA_BCP: 'Transferencia BCP' };
  readonly tipos: Record<string, string> = { INICIAL: 'Registro inicial', APERTURA_HISTORICA: 'Apertura histórica', CORRECCION_CARGO: 'Corrección de cargo', CORRECCION_ABONO: 'Corrección de abono', ANULACION: 'Anulación' };
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelar());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.limpiar(); this.id.set(null); this.aviso.set('La sesión terminó. Inicia sesión para consultar la guía.');
    });
    inject(ActivatedRoute).paramMap.pipe(map(p => p.get('id')), distinctUntilChanged(), takeUntilDestroyed()).subscribe(valor => {
      this.limpiar(); const id = valor && /^[1-9]\d*$/.test(valor) ? Number(valor) : 0;
      this.id.set(Number.isSafeInteger(id) && id <= 2147483647 && id > 0 ? id : null);
      if (this.id()) this.confirmacion.set(this.api.tomarConfirmacion(this.id()!));
      if (this.id()) this.resultadoOperacion.set(this.operaciones.tomarResultado(this.id()!));
      this.aviso.set(!this.id() ? 'El identificador de la guía no es válido.' : !this.auth.estaAutenticado() ? 'Inicia sesión para consultar la guía.' : '');
      if (!this.aviso()) this.cargar('guia');
    });
  }
  puedeVerHistorial(): boolean { return this.api.puedeVerHistorial(); }
  puedeCorregir(): boolean { const g = this.guia().dato; return !!g && this.api.puedeCorregir(g); }
  puedeOperar(tipo: TipoOperacionGuia): boolean { const g = this.guia().dato; return !!g && this.operaciones.permitido(tipo, g); }
  private cancelar(): void { this.peticiones.forEach(p => p.unsubscribe()); this.peticiones.clear(); }
  private limpiar(): void {
    this.confirmacion.set('');
    this.resultadoOperacion.set(null);
    this.cancelar(); this.guia.set(inicial()); this.cliente.set(inicial()); this.credito.set(inicial()); this.aplicaciones.set(inicial()); this.historial.set(inicial());
    this.paginas.aplicaciones = 0; this.paginas.historial = 0;
  }
  actualizar(): void {
    if (this.guia().cargando || !this.id() || !this.auth.estaAutenticado()) return;
    this.limpiar(); this.cargar('guia');
  }
  cargar(seccion: Seccion): void {
    const id = this.id(); if (!id || !this.auth.estaAutenticado()) return;
    if (seccion === 'guia') {
      this.leer('guia', this.guia, this.api.obtener(id), () => {
        this.cargar('cliente'); this.cargar('credito'); this.cargar('aplicaciones');
        if (this.puedeVerHistorial()) this.cargar('historial');
      }); return;
    }
    const guia = this.guia().dato; if (!guia) return;
    switch (seccion) {
      case 'cliente': this.leer(seccion, this.cliente, this.clientesApi.obtener(guia.clienteId).pipe(map(c => {
        if (c?.id !== guia.clienteId || typeof c.nombre !== 'string') throw new Error('Cliente inesperado');
        return { id: c.id, nombre: c.nombre, documento: c.documento, activo: c.activo };
      }))); break;
      case 'credito': this.leer(seccion, this.credito, this.clientesApi.credito(guia.clienteId, 0).pipe(map(c => {
        if (c?.clienteId !== guia.clienteId || typeof c.creditoDisponibleTotal !== 'number' || !Number.isFinite(c.creditoDisponibleTotal)) throw new Error('Crédito inesperado');
        return c;
      }))); break;
      case 'aplicaciones': {
        const page = this.paginas.aplicaciones;
        this.leer(seccion, this.aplicaciones, this.clientesApi.cobranzas(guia.clienteId, page).pipe(map(p => {
          if (!p || p.page !== page || p.size !== 20 || typeof p.hasNext !== 'boolean' || !Array.isArray(p.content) ||
              !p.content.every(c => c.cliente?.id === guia.clienteId && Array.isArray(c.pago?.aplicaciones))) throw new Error('Cobranzas inesperadas');
          // Solo asociaciones explícitas de esta página. No se suman pagos ni aplicaciones.
          const contenido = p.content.map(cobranza => ({ cobranza, aplicaciones: cobranza.pago.aplicaciones.filter(a => a.guiaId === guia.id) })).filter(c => c.aplicaciones.length > 0);
          return { contenido, page: p.page, hasNext: p.hasNext };
        }))); break;
      }
      case 'historial': if (this.puedeVerHistorial()) this.leer(seccion, this.historial, this.api.historial(guia.clienteId, guia.id, this.paginas.historial)); break;
    }
  }
  pagina(seccion: 'aplicaciones' | 'historial', delta: number): void {
    const estado = seccion === 'aplicaciones' ? this.aplicaciones() : this.historial();
    const hasNext = seccion === 'aplicaciones' ? this.aplicaciones().dato?.hasNext : this.historial().dato?.movimientos.hasNext;
    if (estado.cargando || estado.error || !estado.dato || (delta > 0 && !hasNext)) return;
    const page = this.paginas[seccion] + delta; if (page < 0) return;
    this.paginas[seccion] = page; this.cargar(seccion);
  }
  private leer<T>(seccion: Seccion, destino: WritableSignal<Estado<T>>, fuente: Observable<T>, despues?: () => void): void {
    if (destino().cargando) return;
    this.peticiones.get(seccion)?.unsubscribe(); const id = this.id(); destino.set({ ...inicial<T>(), cargando: true });
    const peticion = fuente.subscribe({
      next: dato => {
        if (this.id() !== id || !this.auth.estaAutenticado()) return;
        destino.set({ ...inicial<T>(), dato }); despues?.();
      },
      error: (e: unknown) => {
        if (this.id() !== id || !this.auth.estaAutenticado()) return;
        const codigo = e instanceof HttpErrorResponse ? e.status : -1;
        const error = codigo === 401 ? 'La sesión venció. Inicia sesión nuevamente.' : codigo === 403 ? 'No tienes permisos para consultar esta información.' :
          codigo === 404 ? 'La guía o la información solicitada no existe.' : codigo === 0 ? 'No se pudo conectar con Lionsun. Revisa la conexión.' : 'No se pudo obtener esta información. Puedes reintentar la consulta.';
        destino.set({ ...inicial<T>(), error, codigo });
      },
    }); this.peticiones.set(seccion, peticion);
  }
}
