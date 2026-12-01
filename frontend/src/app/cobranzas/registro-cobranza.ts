import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Icono } from '../shared/icono';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, finalize, map, takeUntil } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { fechaLima, rangoValido } from '../inicio/periodo';
import { importeCanonico } from '../guias/registro-guia.model';
import { penExacto } from '../guias/operacion-guia.model';
import { GuiaParaCobro, MetodoPago, ReciboCobranza, RegistroCobranza, metodosPago } from './registro-cobranza.model';
import { RegistroCobranzaService } from './registro-cobranza.service';

@Component({ selector: 'app-registro-cobranza', imports: [ReactiveFormsModule, RouterLink, DatePipe, Icono],
  templateUrl: './registro-cobranza.html', styleUrls: ['./registro-cobranza.css', './operacion-cobranza.css'] })
export class RegistroDeCobranza {
  readonly api = inject(RegistroCobranzaService);
  private readonly clientesApi = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  private busquedaPeticion?: Subscription;
  private guiasPeticion?: Subscription;
  private creditoPeticion?: Subscription;
  private estadoPeticion?: Subscription;
  private escritura?: Subscription;
  private intento: { clave: string; datos: Readonly<RegistroCobranza> } | null = null;
  private nombreAplicado = '';
  private claveBusqueda = '';
  readonly pen = penExacto;
  readonly metodos = Object.entries(metodosPago);
  readonly etiquetasMetodo = metodosPago;
  readonly busqueda = new FormControl('', { nonNullable: true });
  readonly clientes = signal<Cliente[]>([]);
  readonly cliente = signal<Cliente | null>(null);
  readonly buscando = signal(false);
  readonly clientesBuscados = signal(false);
  readonly errorClientes = signal('');
  readonly paginaClientes = signal(0);
  readonly guias = signal<GuiaParaCobro[]>([]);
  readonly guia = signal<GuiaParaCobro | null>(null);
  readonly cargandoGuias = signal(false);
  readonly errorGuias = signal('');
  readonly paginaGuias = signal(0);
  readonly masGuias = signal(false);
  readonly creditoAnterior = signal<string | null>(null);
  readonly creditoActual = signal<string | null>(null);
  readonly cargandoCredito = signal(false);
  readonly errorCredito = signal('');
  readonly guardando = signal(false);
  readonly bloqueado = signal(false);
  readonly reintentable = signal(false);
  readonly codigo = signal(0);
  readonly error = signal('');
  readonly aviso = signal('');
  readonly recibo = signal<ReciboCobranza | null>(null);
  readonly consultando = signal(false);
  readonly consultaHecha = signal(false);
  readonly errorConsulta = signal('');
  readonly estadoActual = signal('');
  readonly recientes = signal<{ cobranzaId: number; codigoPago: string; monto: string; estado: string; fechaPago: string }[]>([]);
  readonly form = new FormGroup({
    monto: new FormControl('', { nonNullable: true, validators: [c => importeCanonico(c.value) ? null : { monto: true }] }),
    metodoPago: new FormControl<MetodoPago>('EFECTIVO', { nonNullable: true, validators: [c => Object.hasOwn(metodosPago, c.value) ? null : { metodo: true }] }),
    fechaPago: new FormControl(fechaLima(), { nonNullable: true, validators: [c => rangoValido({ desde: c.value, hasta: c.value }) && c.value <= fechaLima() ? null : { fecha: true }] }),
    modoDistribucion: new FormControl<'FIFO' | 'GUIA'>('FIFO', { nonNullable: true, validators: [c => ['FIFO','GUIA'].includes(c.value) ? null : { modo: true }] }),
    referencia: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(100)] }),
    observaciones: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000)] }),
    confirmar: new FormControl(false, { nonNullable: true, validators: [Validators.requiredTrue] }),
  });
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelarPeticiones());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.cancelarPeticiones(); this.intento = null; this.cliente.set(null); this.clientes.set([]); this.guias.set([]); this.guia.set(null);
      this.recibo.set(null); this.recientes.set([]); this.creditoAnterior.set(null); this.creditoActual.set(null); this.estadoActual.set('');
      this.form.reset(); this.busqueda.reset(); this.guardando.set(false); this.bloqueado.set(false); this.reintentable.set(false);
      this.buscando.set(false); this.cargandoGuias.set(false); this.cargandoCredito.set(false); this.consultando.set(false); this.consultaHecha.set(false);
      this.error.set('La sesión terminó. Inicia sesión nuevamente.');
    });
  }
  hoy(): string { return fechaLima(); }
  private cancelarPeticiones(): void { this.busquedaPeticion?.unsubscribe(); this.guiasPeticion?.unsubscribe(); this.creditoPeticion?.unsubscribe(); this.estadoPeticion?.unsubscribe(); this.escritura?.unsubscribe(); }
  buscarClientes(page = 0, forzar = false): void {
    if (!this.api.permitido() || this.bloqueado()) return;
    const nombre = page || forzar ? this.nombreAplicado : this.busqueda.value.trim();
    if (!nombre) { this.errorClientes.set('Escribe parte del nombre para buscar un cliente.'); return; }
    const clave = `${nombre}/${page}`; if (!forzar && clave === this.claveBusqueda) return;
    this.busquedaPeticion?.unsubscribe(); this.claveBusqueda = clave; this.nombreAplicado = nombre; this.paginaClientes.set(page);
    this.clientes.set([]); this.buscando.set(true); this.clientesBuscados.set(false); this.errorClientes.set('');
    this.busquedaPeticion = this.clientesApi.listar({ nombre, dni: '', page, size: 20 }).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.buscando.set(false))).subscribe({
      next: c => { this.clientes.set(c); this.clientesBuscados.set(true); },
      error: () => { if (this.api.permitido()) { this.claveBusqueda = ''; this.errorClientes.set('No se pudieron buscar clientes. Reintenta.'); } },
    });
  }
  paginarClientes(delta: number): void {
    const page = this.paginaClientes() + delta;
    if (page >= 0 && !this.buscando() && !this.errorClientes() && (delta < 0 || this.clientes().length === 20)) this.buscarClientes(page);
  }
  seleccionar(c: Cliente): void {
    if (!this.api.permitido() || this.bloqueado() || !Number.isInteger(c.id) || c.id <= 0) return;
    this.busquedaPeticion?.unsubscribe(); this.buscando.set(false); this.guiasPeticion?.unsubscribe(); this.creditoPeticion?.unsubscribe();
    this.cliente.set({ ...c }); this.guia.set(null); this.guias.set([]); this.paginaGuias.set(0); this.masGuias.set(false); this.errorGuias.set('');
    this.form.controls.confirmar.setValue(false); this.creditoAnterior.set(null); this.creditoActual.set(null); this.cargarCredito();
    if (this.form.controls.modoDistribucion.value === 'GUIA') this.cargarGuias();
  }
  cambiarCliente(): void {
    if (this.bloqueado()) return;
    this.guiasPeticion?.unsubscribe(); this.creditoPeticion?.unsubscribe(); this.cliente.set(null); this.guia.set(null); this.guias.set([]);
    this.creditoAnterior.set(null); this.creditoActual.set(null); this.cargandoGuias.set(false); this.cargandoCredito.set(false); this.form.controls.confirmar.setValue(false);
  }
  cambiarModo(): void {
    if (this.bloqueado()) return;
    this.guia.set(null); this.form.controls.confirmar.setValue(false); this.paginaGuias.set(0);
    if (this.form.controls.modoDistribucion.value === 'GUIA') this.cargarGuias(); else { this.guiasPeticion?.unsubscribe(); this.guias.set([]); this.cargandoGuias.set(false); this.errorGuias.set(''); }
  }
  cargarGuias(): void {
    const c = this.cliente(); if (!c || !this.api.permitido() || this.guardando()) return;
    this.guiasPeticion?.unsubscribe(); this.cargandoGuias.set(true); this.errorGuias.set(''); this.guias.set([]); this.masGuias.set(false);
    this.guiasPeticion = this.api.guias(c.id, this.paginaGuias()).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.cargandoGuias.set(false))).subscribe({
      next: p => { this.guias.set(p.content); this.masGuias.set(p.hasNext); }, error: () => { if (this.api.permitido()) this.errorGuias.set('No se pudieron consultar las guías. Reintenta.'); },
    });
  }
  paginarGuias(delta: number): void {
    const page = this.paginaGuias() + delta;
    if (this.bloqueado() || this.cargandoGuias() || this.errorGuias() || page < 0 || (delta > 0 && !this.masGuias())) return;
    this.guia.set(null); this.paginaGuias.set(page); this.cargarGuias(); this.form.controls.confirmar.setValue(false);
  }
  elegirGuia(id: number): void {
    if (this.bloqueado()) return;
    const g = this.guias().find(g => g.id === id);
    this.guia.set(g && this.guiaValida(g) ? g : null); this.form.controls.confirmar.setValue(false);
  }
  guiaValida(g: GuiaParaCobro): boolean { return g.clienteId === this.cliente()?.id && g.estado === 'VIGENTE' && g.fechaEntrega <= fechaLima(); }
  cargarCredito(): void {
    const c = this.cliente(); if (!c || !this.api.permitido() || this.guardando()) return;
    this.creditoPeticion?.unsubscribe(); this.cargandoCredito.set(true); this.errorCredito.set(''); this.creditoActual.set(null);
    this.creditoPeticion = this.api.credito(c.id).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.cargandoCredito.set(false))).subscribe({
      next: credito => { if (!this.intento && !this.recibo()) this.creditoAnterior.set(credito); this.creditoActual.set(credito); },
      error: () => { if (this.api.permitido()) this.errorCredito.set('No se pudo consultar el crédito disponible. No se calculó ni aplicó crédito.'); },
    });
  }
  guardar(reintentar = false): void {
    if (!this.api.permitido() || this.guardando() || this.recibo() || this.consultando() || this.cargandoCredito() || this.cargandoGuias()) return;
    if (reintentar ? !this.intento || !this.reintentable() : this.bloqueado()) return;
    if (!reintentar) {
      this.form.controls.fechaPago.updateValueAndValidity(); this.form.markAllAsTouched();
      const c = this.cliente(), v = this.form.getRawValue(), g = this.guia();
      if (!c || this.form.invalid || (v.modoDistribucion === 'GUIA' && (!g || !this.guiaValida(g)))) { this.error.set('Selecciona un cliente, revisa los campos y confirma el registro.'); return; }
      this.intento = { clave: crypto.randomUUID(), datos: Object.freeze({ clienteId: c.id, monto: importeCanonico(v.monto)!, metodoPago: v.metodoPago,
        fechaPago: v.fechaPago, modoDistribucion: v.modoDistribucion, ...(v.modoDistribucion === 'GUIA' ? { guiaId: g!.id } : {}), referencia: v.referencia.trim() || null, observaciones: v.observaciones.trim() || null }) };
    }
    const intento = this.intento!;
    this.busquedaPeticion?.unsubscribe(); this.buscando.set(false); this.error.set(''); this.aviso.set(''); this.codigo.set(0);
    this.bloqueado.set(true); this.guardando.set(true); this.reintentable.set(false); this.recientes.set([]);
    this.escritura = this.api.registrar(intento.datos, intento.clave).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.guardando.set(false))).subscribe({
      next: r => { this.recibo.set(r); this.guardando.set(false); this.consultar(); },
      error: (e: unknown) => {
        if (!this.api.permitido()) return;
        const status = e instanceof HttpErrorResponse ? e.status : -1; this.codigo.set(status);
        // El interceptor global excluye /api/auth/*: cubrir sesión vencida al renovar CSRF.
        if (status === 401) { this.auth.limpiar(); void this.router.navigateByUrl('/login', { replaceUrl: true }); return; }
        let codigo = ''; if (e instanceof HttpErrorResponse) { try { codigo = (typeof e.error === 'string' ? JSON.parse(e.error) : e.error)?.codigo; } catch {} }
        const csrf = status === 403 && codigo === 'CSRF_INVALIDO';
        this.error.set(status === 400 ? 'El servidor rechazó los datos. Revisa importe, fecha y distribución.' :
          status === 403 ? csrf ? 'La protección CSRF fue rechazada. Puedes reintentar expresamente con un token nuevo.' : 'No tienes permiso. Un pago que solo genera crédito para un cliente inactivo requiere ADMINISTRADOR.' :
          status === 404 ? 'El cliente o la guía no existe o no está disponible. Revisa la selección.' :
          status === 409 ? 'Existe un conflicto de estado, distribución, idempotencia u otra regla. No implica necesariamente un pago duplicado. Conservamos el envío; consulta antes de decidir.' :
          'No se pudo confirmar el resultado. El pago podría haberse guardado. Consulta sin reenviar o reintenta expresamente el mismo cuerpo y clave.');
        if (status === 400 || status === 404) { this.intento = null; this.bloqueado.set(false); this.form.controls.confirmar.setValue(false); }
        this.reintentable.set(status === 0 || status === -1 || status >= 500 || status === 409 || csrf);
      },
    });
  }
  consultar(): void {
    const c = this.cliente(); if (!c || this.guardando() || this.consultando() || !this.api.permitido()) return;
    const r = this.recibo(); this.consultando.set(true); this.consultaHecha.set(false); this.errorConsulta.set(''); this.estadoActual.set(''); this.recientes.set([]);
    const consulta = r ? this.api.actual(c.id, r.cobranzaId, r.pagoId).pipe(map(pago => [pago])) : this.api.recientes(c.id);
    // GET de evidencia: nunca adopta un pago parecido como confirmación del intento.
    this.estadoPeticion = consulta.pipe(takeUntil(this.auth.alCerrar), finalize(() => this.consultando.set(false))).subscribe({
      next: datos => { this.consultaHecha.set(true); if (r) this.estadoActual.set(datos[0].estado); else this.recientes.set(datos); },
      error: () => { if (this.api.permitido()) this.errorConsulta.set('No se pudo consultar el estado actual. No se reenviaron pagos; el recibo confirmado, si existe, se conserva.'); },
    });
    this.cargarCredito();
    if (r || this.form.controls.modoDistribucion.value === 'GUIA') this.cargarGuias();
  }
  editarRechazado(): void {
    if (![403,409].includes(this.codigo()) || this.guardando() || this.consultando()) return;
    if (window.confirm('Revisa primero la consulta. Preparar otro envío descartará la clave anterior; una consulta parecida no identifica tu intento. ¿Editar el borrador rechazado?')) {
      this.intento = null; this.bloqueado.set(false); this.reintentable.set(false); this.form.controls.confirmar.setValue(false); this.error.set(''); this.codigo.set(0);
    }
  }
  cancelar(): void { if (!this.guardando()) void this.router.navigateByUrl('/app/cobranzas'); }
  puedeSalir(): boolean {
    if (!this.auth.estaAutenticado() || this.recibo()) return true;
    if (this.guardando()) { this.aviso.set('Espera a que termine el envío antes de salir.'); return false; }
    if (this.intento) return window.confirm('El pago pudo procesarse. Salir no lo revierte y perderás la clave local del intento. ¿Salir de todos modos?');
    return !this.cliente() && !this.form.dirty || window.confirm('Hay datos sin guardar. ¿Descartarlos y salir?');
  }
  @HostListener('window:beforeunload', ['$event']) antesDeSalir(e: BeforeUnloadEvent): void {
    if (this.auth.estaAutenticado() && !this.recibo() && (this.guardando() || this.intento || this.cliente() || this.form.dirty)) { e.preventDefault(); e.returnValue = ''; }
  }
}
