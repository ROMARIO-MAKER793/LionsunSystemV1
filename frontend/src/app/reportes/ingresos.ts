import { Component, OnDestroy, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icono } from '../shared/icono';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription, finalize } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { MetodoPago, metodosPago } from '../cobranzas/registro-cobranza.model';
import { Periodo, rangoPeriodo, rangoValido } from '../inicio/periodo';
import { penExacto } from '../guias/operacion-guia.model';
import { ReportesNav } from './reportes-nav';
import { IngresosService } from './ingresos.service';
import { ExportarCobranzas } from './exportar-cobranzas';
import { ConsultaIngresos, Persona, ReporteIngresos, VistaIngresos } from './ingresos.model';

@Component({ selector: 'app-ingresos', imports: [FormsModule, RouterLink, DatePipe, ReportesNav, Icono],
  templateUrl: './ingresos.html', styleUrls: ['./deudas.css', './ingresos.css'] })
export class ReporteDeIngresos implements OnDestroy {
  readonly csv=inject(ExportarCobranzas);
  readonly exportando=signal(false);readonly errorCsv=signal('');private descarga?:Subscription;
  exportar(){
    if(this.exportando()||!this.csv.permitido()||this.pendiente()||!this.aplicado||!this.reporte())return;
    const c={...this.aplicado};this.errorCsv.set('');this.exportando.set(true);
    this.descarga=this.csv.obtener(c).pipe(finalize(()=>this.exportando.set(false))).subscribe({next:b=>{try{this.csv.descargar(b,`cobranzas-${c.desde}-${c.hasta}.csv`);}catch{this.errorCsv.set('El navegador no pudo iniciar la descarga. Vuelve a intentarlo explícitamente.');}},error:e=>this.errorCsv.set(e instanceof HttpErrorResponse&&e.status===422?'Más de 1.000 movimientos. Reduce los filtros.':e instanceof HttpErrorResponse&&e.status===400?'La exportación admite como máximo 31 días inclusivos.':e instanceof HttpErrorResponse&&e.status===403?'No tienes permiso para exportar.':'No se pudo descargar un CSV completo. Vuelve a intentarlo explícitamente.')});
  }
  readonly api = inject(IngresosService);
  private readonly clientesApi = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  readonly pen = penExacto;
  readonly metodos = Object.entries(metodosPago) as [MetodoPago, string][];
  readonly etiquetasMetodo = metodosPago;
  readonly reporte = signal<ReporteIngresos | null>(null);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly pendiente = signal(false);
  readonly seleccionado = signal<Cliente | null>(null);
  readonly cobrador = signal<Persona | null>(null);
  readonly clientes = signal<Cliente[]>([]);
  readonly buscando = signal(false);
  readonly busquedaRealizada = signal(false);
  readonly errorBusqueda = signal('');
  readonly siguienteBusqueda = signal(false);
  periodo: Periodo = 'mes';
  rango = rangoPeriodo('mes');
  metodo: MetodoPago | '' = '';
  vista: VistaIngresos = 'MOVIMIENTOS';
  nombre = '';
  pageBusqueda = 0;
  private nombreConsultado = '';
  private consulta?: Subscription;
  private consultaClientes?: Subscription;
  private aplicado?: ConsultaIngresos;
  private readonly cierre = this.auth.alCerrar.subscribe(() => this.limpiarEstado());
  constructor() { if (this.api.permitido()) this.consultar(); }
  pagina() {
    const r = this.reporte(); return r ? r.vista === 'MOVIMIENTOS' ? r.movimientos : r.grupos : null;
  }
  cambiarPeriodo(): void {
    if (this.periodo !== 'personalizado') this.rango = rangoPeriodo(this.periodo);
    this.editarFiltros();
  }
  editarFechas(): void { this.periodo = 'personalizado'; this.editarFiltros(); }
  editarFiltros(): void {
    this.descarga?.unsubscribe();this.errorCsv.set('');
    this.consulta?.unsubscribe(); this.reporte.set(null); this.error.set(''); this.pendiente.set(true);
  }
  consultar(vista = this.vista): void {
    if (!this.api.permitido()) return;
    this.consulta?.unsubscribe(); this.reporte.set(null); this.error.set('');
    if (!rangoValido(this.rango)) { this.error.set('Indica fechas válidas: Desde debe ser anterior o igual a Hasta.'); return; }
    this.vista = vista;
    this.aplicado = { ...this.rango, clienteId: this.seleccionado()?.id ?? null, cobradorId: this.cobrador()?.id ?? null,
      metodoPago: this.metodo || null, vista, page: 0 };
    this.cargar(this.aplicado);
  }
  actualizar(): void {
    if (this.pendiente() || !this.aplicado) this.consultar(); else this.cargar(this.aplicado);
  }
  cambiarPagina(page: number): void { if (this.aplicado && !this.pendiente()) this.cargar({ ...this.aplicado, page }); }
  private cargar(c: ConsultaIngresos): void {
    this.descarga?.unsubscribe();this.errorCsv.set('');
    if (!this.api.permitido()) return;
    this.consulta?.unsubscribe(); this.aplicado = { ...c }; this.reporte.set(null); this.error.set(''); this.pendiente.set(false); this.cargando.set(true);
    this.consulta = this.api.consultar(c).pipe(finalize(() => this.cargando.set(false))).subscribe({
      next: r => this.reporte.set(r), error: e => this.error.set(this.mensaje(e)),
    });
  }
  buscar(page = 0): void {
    if (!this.api.permitido()) return;
    this.consultaClientes?.unsubscribe(); this.clientes.set([]); this.errorBusqueda.set(''); this.siguienteBusqueda.set(false);
    if (!this.nombre.trim()) { this.busquedaRealizada.set(false); this.errorBusqueda.set('Escribe un nombre para buscar un cliente.'); return; }
    if (page === 0) this.nombreConsultado = this.nombre.trim();
    this.pageBusqueda = page; this.buscando.set(true); this.busquedaRealizada.set(true);
    this.consultaClientes = this.clientesApi.listar({ nombre: this.nombreConsultado, dni: '', page, size: 20 })
      .pipe(finalize(() => this.buscando.set(false))).subscribe({ next: c => { this.clientes.set(c); this.siguienteBusqueda.set(c.length === 20); },
        error: e => this.errorBusqueda.set(this.mensaje(e)) });
  }
  cambiarNombre(): void {
    this.consultaClientes?.unsubscribe(); this.clientes.set([]); this.errorBusqueda.set(''); this.busquedaRealizada.set(false); this.siguienteBusqueda.set(false);
  }
  seleccionar(c: Cliente): void {
    this.consultaClientes?.unsubscribe(); this.seleccionado.set(c); this.clientes.set([]); this.busquedaRealizada.set(false); this.errorBusqueda.set('');
    this.consultar();
  }
  filtrarCobrador(p: Persona): void { this.cobrador.set(p); this.consultar(); }
  quitarCobrador(): void { this.cobrador.set(null); this.consultar(); }
  quitarCliente(): void { this.seleccionado.set(null); this.consultar(); }
  limpiar(): void {
    this.consultaClientes?.unsubscribe(); this.clientes.set([]); this.seleccionado.set(null); this.cobrador.set(null); this.nombre = '';
    this.errorBusqueda.set(''); this.busquedaRealizada.set(false); this.siguienteBusqueda.set(false); this.pageBusqueda = 0;
    this.metodo = ''; this.periodo = 'mes'; this.rango = rangoPeriodo('mes'); this.consultar();
  }
  private mensaje(e: unknown): string {
    const s = e instanceof HttpErrorResponse ? e.status : -1;
    if (s === 401) return 'Tu sesión expiró. Inicia sesión nuevamente.';
    if (s === 403) return 'No tienes permiso para consultar este reporte.';
    if (s === 400) return 'El servidor rechazó el período o los filtros. Revísalos y vuelve a consultar.';
    if (s === 0) return 'No se pudo conectar. Comprueba la conexión y pulsa Actualizar.';
    if (s >= 500) return 'El reporte no está disponible en este momento. Puedes volver a consultar con Actualizar.';
    return 'No se pudo interpretar el reporte. Actualiza para consultar nuevamente.';
  }
  private limpiarEstado(): void {
    this.descarga?.unsubscribe();this.errorCsv.set('');
    this.consulta?.unsubscribe(); this.consultaClientes?.unsubscribe(); this.reporte.set(null); this.clientes.set([]); this.seleccionado.set(null); this.cobrador.set(null);
    this.aplicado = undefined; this.error.set(''); this.errorBusqueda.set(''); this.nombre = ''; this.nombreConsultado = ''; this.pageBusqueda = 0;
    this.busquedaRealizada.set(false); this.siguienteBusqueda.set(false); this.pendiente.set(false); this.metodo = ''; this.periodo = 'mes'; this.rango = rangoPeriodo('mes'); this.vista = 'MOVIMIENTOS';
  }
  ngOnDestroy(): void { this.limpiarEstado(); this.cierre.unsubscribe(); }
}
