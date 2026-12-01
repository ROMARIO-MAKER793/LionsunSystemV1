import { Component, DestroyRef, WritableSignal, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe, NgTemplateOutlet } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable, Subscription, distinctUntilChanged, map } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ClientesService } from './clientes.service';
import { ClienteDetalle, EstadoCuenta, GuiaCliente, Pagina, CobranzaCliente, CreditoCliente, MovimientosCredito } from './ficha-cliente.model';
import { Icono } from '../shared/icono';
import { EstadoCliente } from '../shared/estado-cliente';

interface Estado<T> { dato: T | null; cargando: boolean; error: string; codigo: number }
type Tab = 'guias' | 'pagos' | 'credito' | 'datos';
type Seccion = 'datos' | 'cuenta' | 'guias' | 'pagos' | 'credito' | 'movimientos';
type Paginada = 'guias' | 'pagos' | 'credito' | 'movimientos';
const inicial = <T>(): Estado<T> => ({ dato: null, cargando: false, error: '', codigo: 0 });
const paginaValida = <T>(dato: Pagina<T>, page: number): boolean => !!dato && Array.isArray(dato.content) &&
  dato.content.length <= 20 && dato.page === page && dato.size === 20 && typeof dato.hasNext === 'boolean';

@Component({
  selector: 'app-ficha-cliente', imports: [CurrencyPipe, DatePipe, RouterLink, NgTemplateOutlet, Icono, EstadoCliente],
  templateUrl: './ficha-cliente.html', styleUrl: './ficha-cliente.css',
})
export class FichaCliente {
  private readonly api = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private readonly peticiones = new Map<Seccion, Subscription>();
  readonly id = signal<number | null>(null);
  readonly aviso = signal('');
  readonly confirmacion = signal('');
  readonly pestana = signal<Tab>('guias');
  readonly pestanas: { id: Tab; texto: string }[] = [
    { id: 'guias', texto: 'Guías' }, { id: 'pagos', texto: 'Pagos' },
    { id: 'credito', texto: 'Crédito' }, { id: 'datos', texto: 'Datos' },
  ];
  readonly datos = signal(inicial<ClienteDetalle>());
  readonly cuenta = signal(inicial<EstadoCuenta>());
  readonly guias = signal(inicial<Pagina<GuiaCliente>>());
  readonly pagos = signal(inicial<Pagina<CobranzaCliente>>());
  readonly credito = signal(inicial<CreditoCliente>());
  readonly movimientos = signal(inicial<MovimientosCredito>());
  readonly paginas: Record<Paginada, number> = { guias: 0, pagos: 0, credito: 0, movimientos: 0 };
  readonly metodos: Record<string, string> = { EFECTIVO: 'Efectivo', YAPE: 'Yape', PLIN: 'Plin', TRANSFERENCIA_BCP: 'Transferencia BCP' };
  readonly eventos: Record<string, string> = {
    INGRESO_PAGO: 'Ingreso de pago', APLICACION_PAGO: 'Aplicación de pago',
    COMPENSACION_APLICACION: 'Compensación de aplicación', REVERSION_PAGO: 'Reversión de pago',
  };

  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelar());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.limpiar(); this.id.set(null); this.aviso.set('La sesión terminó. Inicia sesión para consultar el cliente.');
    });
    inject(ActivatedRoute).paramMap.pipe(map(p => p.get('id')), distinctUntilChanged(), takeUntilDestroyed()).subscribe(valor => {
      this.limpiar();
      const id = valor && /^[1-9]\d*$/.test(valor) ? Number(valor) : 0;
      this.id.set(Number.isSafeInteger(id) && id <= 2147483647 && id > 0 ? id : null);
      if (this.id()) this.confirmacion.set(this.api.tomarConfirmacion(this.id()!));
      this.aviso.set(!this.id() ? 'El identificador del cliente no es válido.' :
        !this.auth.estaAutenticado() ? 'Inicia sesión para consultar el cliente.' : '');
      if (this.aviso()) return;
      this.cargar('datos'); this.cargar('cuenta'); this.cargar('guias');
    });
  }
  private cancelar(): void { this.peticiones.forEach(p => p.unsubscribe()); this.peticiones.clear(); }
  private limpiar(): void {
    this.cancelar(); this.pestana.set('guias');
    this.confirmacion.set('');
    this.datos.set(inicial()); this.cuenta.set(inicial()); this.guias.set(inicial());
    this.pagos.set(inicial()); this.credito.set(inicial()); this.movimientos.set(inicial());
    for (const seccion of ['guias', 'pagos', 'credito', 'movimientos'] as const) this.paginas[seccion] = 0;
  }
  seleccionar(tab: Tab): void {
    this.pestana.set(tab);
    if (tab === 'credito') { this.cargar('credito'); this.cargar('movimientos'); }
    else if (tab !== 'datos') this.cargar(tab);
  }
  puedeEditar(): boolean { return this.api.puedeEditar(); }
  puedeCambiarEstado(): boolean { return this.api.puedeCambiarEstado(); }
  teclado(evento: KeyboardEvent, indice: number): void {
    const tecla = evento.key;
    if (!['ArrowRight', 'ArrowLeft', 'Home', 'End'].includes(tecla)) return;
    evento.preventDefault();
    const siguiente = tecla === 'Home' ? 0 : tecla === 'End' ? 3 : (indice + (tecla === 'ArrowRight' ? 1 : 3)) % 4;
    const tab = this.pestanas[siguiente].id;
    this.seleccionar(tab);
    const boton = evento.currentTarget as HTMLButtonElement;
    boton.parentElement?.querySelector<HTMLButtonElement>(`#tab-${tab}`)?.focus();
  }
  actualizar(): void {
    this.cargar('datos', true); this.cargar('cuenta', true);
    for (const seccion of ['guias', 'pagos', 'credito', 'movimientos'] as const) {
      const estado = this[seccion]();
      if (estado.dato !== null || estado.error || estado.cargando) this.cargar(seccion, true);
    }
  }
  pagina(seccion: Paginada, delta: number): void {
    const estado = this[seccion]();
    if (estado.cargando || estado.error || !estado.dato || (delta > 0 && !estado.dato.hasNext)) return;
    const page = this.paginas[seccion] + delta;
    if (page < 0) return;
    this.paginas[seccion] = page; this.cargar(seccion, true);
  }
  cargar(seccion: Seccion, forzar = false): void {
    const id = this.id();
    if (!id || !this.auth.estaAutenticado()) return;
    const page = seccion === 'datos' || seccion === 'cuenta' ? 0 : this.paginas[seccion];
    switch (seccion) {
      case 'datos': this.leer(seccion, this.datos, () => this.api.obtener(id), forzar, d => d?.id === id); break;
      case 'cuenta': this.leer(seccion, this.cuenta, () => this.api.estadoCuenta(id), forzar, d => d?.cliente?.id === id); break;
      case 'guias': this.leer(seccion, this.guias, () => this.api.guias(id, page), forzar,
        d => paginaValida(d, page) && d.content.every(g => g.clienteId === id && typeof g.numeroGuia === 'string')); break;
      case 'pagos': this.leer(seccion, this.pagos, () => this.api.cobranzas(id, page), forzar,
        d => paginaValida(d, page) && d.content.every(c => c.cliente?.id === id)); break;
      case 'credito': this.leer(seccion, this.credito, () => this.api.credito(id, page), forzar,
        d => paginaValida(d, page) && d.clienteId === id); break;
      case 'movimientos': this.leer(seccion, this.movimientos, () => this.api.movimientosCredito(id, page), forzar,
        d => paginaValida(d, page) && d.clienteId === id); break;
    }
  }
  private leer<T>(seccion: Seccion, destino: WritableSignal<Estado<T>>, fuente: () => Observable<T>, forzar: boolean, validar: (dato: T) => boolean): void {
    if (destino().cargando || (!forzar && destino().dato !== null)) return;
    this.peticiones.get(seccion)?.unsubscribe();
    const id = this.id();
    destino.set({ ...inicial<T>(), cargando: true });
    const peticion = fuente().pipe(map(dato => {
      if (!validar(dato)) throw new Error('Respuesta de cliente inesperada');
      return dato;
    })).subscribe({
      next: dato => {
        if (this.id() === id && this.auth.estaAutenticado()) destino.set({ ...inicial<T>(), dato });
      },
      error: (e: unknown) => {
        if (this.id() !== id || !this.auth.estaAutenticado()) return;
        const codigo = e instanceof HttpErrorResponse ? e.status : -1;
        const error = codigo === 401 ? 'La sesión venció. Inicia sesión nuevamente.' :
          codigo === 403 ? 'No tienes permisos para consultar esta información.' :
          codigo === 404 ? 'El cliente o la información solicitada no existe.' :
          codigo === 0 ? 'No se pudo conectar con Lionsun. Revisa la conexión.' : 'No se pudo obtener la información. Vuelve a intentarlo.';
        destino.set({ ...inicial<T>(), error, codigo });
      },
    });
    this.peticiones.set(seccion, peticion);
  }
}
