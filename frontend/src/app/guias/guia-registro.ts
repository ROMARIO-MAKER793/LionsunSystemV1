import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { CanDeactivateFn, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, finalize, takeUntil } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { GuiaCliente } from '../clientes/ficha-cliente.model';
import { fechaLima, rangoValido } from '../inicio/periodo';
import { GuiasService } from './guias.service';
import { Icono } from '../shared/icono';
import { LoteApertura, RegistroApertura, RegistroGuia, importeCanonico } from './registro-guia.model';

const validarImporte = (c: AbstractControl): ValidationErrors | null => typeof c.value === 'string' && importeCanonico(c.value) ? null : { importe: true };
const validarDocenas = (c: AbstractControl): ValidationErrors | null =>
  typeof c.value === 'string' && /^[0-9]+$/.test(c.value) && Number.isSafeInteger(Number(c.value)) && Number(c.value) > 0 && Number(c.value) <= 2147483647 ? null : { docenas: true };
const validarFecha = (c: AbstractControl): ValidationErrors | null =>
  typeof c.value === 'string' && rangoValido({ desde: c.value, hasta: c.value }) && c.value <= fechaLima() ? null : { fecha: true };

@Component({ selector: 'app-guia-registro', imports: [ReactiveFormsModule, RouterLink, DatePipe, Icono],
  templateUrl: './guia-registro.html', styleUrl: './guia-registro.css' })
export class RegistroDeGuia {
  private readonly api = inject(GuiasService);
  private readonly clientesApi = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  private clientesPeticion?: Subscription;
  private numeroPeticion?: Subscription;
  private escritura?: Subscription;
  private consultaLote?: Subscription;
  private intento: { clave: string; datos: Readonly<RegistroGuia | RegistroApertura> } | null = null;
  private guardado = false;
  private claveClientes = '';
  readonly cliente = signal<Cliente | null>(null);
  readonly clientes = signal<Cliente[]>([]);
  readonly clientesCargando = signal(false);
  readonly clientesConsultados = signal(false);
  readonly clientesError = signal('');
  readonly clientesPagina = signal(0);
  private nombreAplicado = '';
  readonly busqueda = new FormControl('', { nonNullable: true });
  readonly guardando = signal(false);
  readonly bloqueado = signal(false);
  readonly reintentable = signal(false);
  readonly error = signal('');
  readonly aviso = signal('');
  readonly codigo = signal(0);
  readonly numeroCargando = signal(false);
  readonly numeroConsultado = signal('');
  readonly encontrada = signal<GuiaCliente | null>(null);
  readonly consultaNumero = signal('');
  readonly historica = signal(false);
  readonly lote = signal<LoteApertura | null>(null);
  readonly loteCargando = signal(false);
  readonly apertura = new FormGroup({
    referencia: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(150)] }),
    motivo: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(1000)] }),
    referenciaConciliacion: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(150)] }),
    importeOriginal: new FormControl('', { nonNullable: true }),
    pagoPrevio: new FormControl('', { nonNullable: true }),
    vendedorId: new FormControl('', { nonNullable: true, validators: [Validators.pattern(/^[1-9][0-9]{0,9}$/), Validators.max(2147483647)] }),
    confirmar: new FormControl(false, { nonNullable: true, validators: [Validators.requiredTrue] }),
  });
  readonly form = new FormGroup({
    numeroGuia: new FormControl('', { nonNullable: true, validators: [Validators.pattern(/^[0-9]{6}$/), Validators.required] }),
    fechaEntrega: new FormControl(fechaLima(), { nonNullable: true, validators: [validarFecha] }),
    cantidadDocenas: new FormControl('', { nonNullable: true, validators: [validarDocenas] }),
    importeTotal: new FormControl('', { nonNullable: true, validators: [validarImporte] }),
    observaciones: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000)] }),
  });
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelarPeticiones());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.cancelarPeticiones(); this.intento = null; this.cliente.set(null); this.clientes.set([]); this.form.reset(); this.busqueda.reset();
      this.apertura.reset(); this.lote.set(null); this.historica.set(false);
      this.encontrada.set(null); this.numeroConsultado.set(''); this.consultaNumero.set(''); this.numeroCargando.set(false); this.clientesCargando.set(false);
      this.guardando.set(false); this.error.set('La sesión terminó. Inicia sesión nuevamente.');
    });
  }
  permitido(): boolean { return this.auth.estaAutenticado() && this.api.puedeCrear(); }
  puedeAbrir(): boolean { return this.auth.estaAutenticado() && this.auth.usuario()?.rol === 'ADMINISTRADOR'; }
  cambiarModo(historica: boolean): void {
    if (!this.puedeAbrir() || this.guardando() || this.bloqueado()) return;
    this.consultaLote?.unsubscribe();
    this.historica.set(historica); this.lote.set(null); this.error.set(''); this.apertura.reset();
    const docenas = this.form.controls.cantidadDocenas;
    docenas.setValidators(historica ? c => c.value === '' ? null : validarDocenas(c) : validarDocenas);
    docenas.updateValueAndValidity();
    if (!historica) {
      if (this.cliente()?.activo === false) this.cliente.set(null);
      return;
    }
    this.loteCargando.set(true);
    this.consultaLote = this.api.loteApertura().pipe(takeUntil(this.auth.alCerrar), finalize(() => this.loteCargando.set(false))).subscribe({
      next: lote => {
        this.lote.set(lote);
        if (lote.estado !== 'EN_CARGA') this.error.set('El lote ya está conciliado.');
      },
      error: () => {
        if (this.puedeAbrir()) this.error.set('No se pudo consultar el lote de apertura configurado.');
      },
    });
  }
  hoy(): string { return fechaLima(); }
  numeroObjetivo(): string { return this.intento?.datos.numeroGuia ?? this.form.controls.numeroGuia.value; }
  private cancelarPeticiones(): void { this.clientesPeticion?.unsubscribe(); this.numeroPeticion?.unsubscribe(); this.escritura?.unsubscribe(); this.consultaLote?.unsubscribe(); }
  buscarClientes(page = 0, forzar = false): void {
    if (!this.permitido() || this.bloqueado()) return;
    const nombre = forzar || page !== 0 ? this.nombreAplicado : this.busqueda.value.trim();
    const clave = `${nombre}/${page}`; if (!forzar && clave === this.claveClientes) return;
    this.clientesPeticion?.unsubscribe(); this.claveClientes = clave; this.nombreAplicado = nombre; this.clientesPagina.set(page);
    this.clientes.set([]); this.clientesConsultados.set(false); this.clientesCargando.set(true); this.clientesError.set('');
    this.clientesPeticion = this.clientesApi.listar({ page, size: 20, nombre, dni: '' }).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.clientesCargando.set(false))).subscribe({
      next: clientes => { this.clientes.set(clientes); this.clientesConsultados.set(true); },
      error: () => { if (this.auth.estaAutenticado()) { this.claveClientes = ''; this.clientesError.set('No se pudo consultar clientes. Puedes reintentar la búsqueda.'); } },
    });
  }
  paginaClientes(delta: number): void {
    if (this.clientesCargando() || this.clientesError() || (delta > 0 && this.clientes().length < 20)) return;
    const page = this.clientesPagina() + delta;
    if (page >= 0) { this.busqueda.setValue(this.nombreAplicado); this.buscarClientes(page); }
  }
  seleccionar(cliente: Cliente): void {
    if (!this.permitido() || this.bloqueado() || (!cliente.activo && !this.historica()) || !Number.isInteger(cliente.id) || cliente.id <= 0) return;
    this.cliente.set({ ...cliente }); this.clientesPeticion?.unsubscribe(); this.clientesCargando.set(false);
  }
  cambiarCliente(): void { if (!this.bloqueado() && !this.guardando()) this.cliente.set(null); }
  comprobarNumero(): void {
    if (!this.permitido() || this.guardando() || this.numeroCargando()) return;
    const numero = this.numeroObjetivo();
    this.encontrada.set(null);
    if (!/^[0-9]{6}$/.test(numero)) { this.consultaNumero.set('Escribe un número de exactamente seis dígitos.'); this.numeroConsultado.set(numero); return; }
    this.numeroPeticion?.unsubscribe(); this.encontrada.set(null); this.numeroConsultado.set(numero); this.consultaNumero.set(''); this.numeroCargando.set(true);
    this.numeroPeticion = this.api.porNumero(numero).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.numeroCargando.set(false))).subscribe({
      next: guia => { this.encontrada.set(guia); this.consultaNumero.set('Existe una guía con este número. Revisar sus datos no demuestra qué operación la creó. No se ha reenviado ni adoptado el registro.'); },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        this.consultaNumero.set(e instanceof HttpErrorResponse && e.status === 404 ? 'No se encontró una guía con este número en esta consulta. No garantiza disponibilidad ni descarta una solicitud que siga en proceso.' :
          e instanceof HttpErrorResponse && e.status === 403 ? 'No tienes permiso para consultar este número.' : 'No se pudo comprobar el número. No se ha reenviado la operación.');
      },
    });
  }
  guardar(reintentar = false): void {
    if (!this.permitido() || this.guardando() || this.guardado || this.numeroCargando()) return;
    if (reintentar ? !this.intento || !this.reintentable() : this.bloqueado()) return;
    if (!reintentar) {
      this.form.controls.fechaEntrega.updateValueAndValidity(); this.form.markAllAsTouched();
      const cliente = this.cliente();
      if (!cliente || (!cliente.activo && !this.historica()) || this.form.invalid) {
        this.error.set(this.historica() ? 'Selecciona un cliente y revisa los datos de la apertura.' : 'Selecciona un cliente activo y revisa los campos indicados.'); return;
      }
      const valor = this.form.getRawValue();
      const comunes = { clienteId: cliente.id, numeroGuia: valor.numeroGuia, fechaEntrega: valor.fechaEntrega, observaciones: valor.observaciones.trim() || null };
      const saldo = importeCanonico(valor.importeTotal)!;
      if (this.historica()) {
        const lote = this.lote(), apertura = this.apertura.getRawValue();
        const original = importeCanonico(apertura.importeOriginal);
        const previo = importeCanonico(apertura.pagoPrevio, true);
        if (!this.puedeAbrir() || lote?.estado !== 'EN_CARGA' || valor.fechaEntrega >= lote.fechaCorte ||
            this.apertura.invalid || !apertura.referencia.trim() || !apertura.motivo.trim() ||
            (!!apertura.importeOriginal.trim() && !original) || (!!apertura.pagoPrevio.trim() && !previo)) {
          this.error.set('Verifica el corte, los importes y la evidencia documental. Confirma la apertura antes de guardar.'); return;
        }
        const datos = { ...comunes, loteId: lote.id, cantidadDocenas: valor.cantidadDocenas ? Number(valor.cantidadDocenas) : null,
          vendedorId: apertura.vendedorId ? Number(apertura.vendedorId) : null,
          referencia: apertura.referencia.trim(), motivo: apertura.motivo.trim(), referenciaConciliacion: apertura.referenciaConciliacion.trim() || null,
          importeOriginal: original, pagoPrevio: previo, saldoApertura: saldo };
        this.intento = { clave: crypto.randomUUID(), datos: Object.freeze(datos) };
      } else {
        this.intento = { clave: crypto.randomUUID(), datos: Object.freeze({ ...comunes,
          cantidadDocenas: Number(valor.cantidadDocenas), importeTotal: saldo }) };
      }
    }
    const intento = this.intento!;
    this.encontrada.set(null); this.numeroConsultado.set(''); this.consultaNumero.set('');
    this.clientesPeticion?.unsubscribe(); this.clientesCargando.set(false); this.guardando.set(true); this.bloqueado.set(true); this.reintentable.set(false); this.error.set(''); this.aviso.set(''); this.codigo.set(0);
    this.escritura = this.api.registrar(intento.datos, intento.clave).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.guardando.set(false))).subscribe({
      next: recibo => { this.guardado = true; void this.router.navigateByUrl(`/app/guias/${recibo.guia.id}`); },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        const status = e instanceof HttpErrorResponse ? e.status : -1;
        const csrf = e instanceof HttpErrorResponse && typeof e.error === 'object' && e.error?.codigo === 'CSRF_INVALIDO'; this.codigo.set(status);
        this.error.set(status === 400 ? (this.historica() ? 'El servidor rechazó la apertura. Revisa fechas, importes y evidencia de conciliación.' : 'El servidor rechazó los datos. Revisa número, fecha, docenas, importe y observaciones.') :
          status === 401 ? 'La sesión venció. Inicia sesión nuevamente.' :
          status === 403 ? csrf ? 'La protección CSRF fue rechazada. No se repitió el envío; puedes reintentarlo expresamente con protección renovada.' : 'No tienes autorización para registrar esta guía. No se repetirá el envío automáticamente.' :
          status === 404 ? 'El cliente o responsable ya no está disponible. Revisa la selección.' :
          status === 409 ? (this.historica() ? 'Apertura en conflicto. Revisa el lote, el número y la referencia documental antes de volver a enviar.' : 'Existe un conflicto: puede ser número ocupado, cliente inactivo o idempotencia. Consulta el número y revisa los datos; no se ha reenviado la operación.') :
          'No se pudo confirmar el resultado. La guía podría haberse creado. Consulta primero el número; un reintento debe conservar el mismo envío.');
        if (status === 400 || status === 404) { this.intento = null; this.bloqueado.set(false); }
        this.reintentable.set(status === 0 || status === -1 || status >= 500 || status === 409 || (status === 403 && csrf));
      },
    });
  }
  corregirFormulario(): void {
    if (this.codigo() !== 409 || this.guardando()) return;
    if (window.confirm('Se descartará la clave del envío rechazado para preparar una operación nueva. Revisa primero el número y el cliente. ¿Continuar?')) {
      this.intento = null; this.bloqueado.set(false); this.reintentable.set(false); this.codigo.set(0); this.error.set('');
    }
  }
  cancelar(): void { if (!this.guardando()) void this.router.navigateByUrl('/app/guias'); }
  private tieneDatos(): boolean {
    const v = this.form.getRawValue(); return !!this.cliente() || !!(v.numeroGuia || v.cantidadDocenas || v.importeTotal || v.observaciones) ||
      v.fechaEntrega !== fechaLima() || (this.historica() && this.apertura.dirty);
  }
  puedeSalir(): boolean {
    if (!this.auth.estaAutenticado() || this.guardado) return true;
    if (this.guardando()) { this.aviso.set('Espera a que termine el envío antes de salir.'); return false; }
    if (this.intento) return window.confirm('Salir no revierte un registro confirmado y perderás la clave local para recuperar el mismo envío. Comprueba primero el número. ¿Salir de todos modos?');
    return !this.tieneDatos() || window.confirm('Tienes datos sin guardar. ¿Descartarlos y salir?');
  }
  @HostListener('window:beforeunload', ['$event']) antesDeSalir(evento: BeforeUnloadEvent): void {
    if (!this.guardado && this.auth.estaAutenticado() && (this.guardando() || this.intento || this.tieneDatos())) { evento.preventDefault(); evento.returnValue = ''; }
  }
}
export const registroGuiaGuard: CanDeactivateFn<RegistroDeGuia> = componente => componente.puedeSalir();
