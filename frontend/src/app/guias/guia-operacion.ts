import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, distinctUntilChanged, finalize, map, takeUntil } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ClientesService } from '../clientes/clientes.service';
import { importeCanonico } from './registro-guia.model';
import { OperacionesGuiaService } from './operaciones-guia.service';
import { ComandoGuia, GuiaFinanciera, TipoOperacionGuia, penExacto } from './operacion-guia.model';

@Component({ selector: 'app-guia-operacion', imports: [ReactiveFormsModule],
  templateUrl: './guia-operacion.html', styleUrl: './guia-operacion.css' })
export class OperacionDeGuia {
  private readonly api = inject(OperacionesGuiaService);
  private readonly clientes = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly tipo: TipoOperacionGuia = this.ruta.snapshot.data['operacion'];
  readonly titulo = this.tipo === 'importe' ? 'Corregir importe' : 'Anular guía';
  readonly pen = penExacto;
  private lectura?: Subscription;
  private lecturaCliente?: Subscription;
  private escritura?: Subscription;
  private intento: { base: GuiaFinanciera; comando: Readonly<ComandoGuia>; clave: string } | null = null;
  private guardado = false;
  readonly id = signal<number | null>(null);
  readonly base = signal<GuiaFinanciera | null>(null);
  readonly actuales = signal<GuiaFinanciera | null>(null);
  readonly cliente = signal('');
  readonly errorCliente = signal('');
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly bloqueado = signal(false);
  readonly reintentable = signal(false);
  readonly error = signal('');
  readonly aviso = signal('');
  readonly form = new FormGroup({
    nuevoImporte: new FormControl('', { nonNullable: true, validators: [(c: AbstractControl) =>
      this.tipo === 'anulacion' || importeCanonico(c.value) ? null : { importe: true }] }),
    motivo: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000), (c: AbstractControl) => c.value.trim() ? null : { obligatorio: true }] }),
    confirmar: new FormControl(false, { nonNullable: true, validators: [Validators.requiredTrue] }),
  });
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelarPeticiones());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.limpiar(); this.id.set(null); this.error.set('La sesión terminó. Inicia sesión nuevamente.');
    });
    this.ruta.paramMap.pipe(map(p => p.get('id')), distinctUntilChanged(), takeUntilDestroyed()).subscribe(texto => {
      this.limpiar(); const id = texto && /^[1-9]\d*$/.test(texto) ? Number(texto) : 0;
      this.id.set(Number.isSafeInteger(id) && id > 0 && id <= 2147483647 ? id : null);
      if (!this.id()) this.error.set('El identificador de la guía no es válido.'); else this.consultar();
    });
  }
  private cancelarPeticiones(): void { this.lectura?.unsubscribe(); this.lecturaCliente?.unsubscribe(); this.escritura?.unsubscribe(); }
  private limpiar(): void {
    this.cancelarPeticiones(); this.base.set(null); this.actuales.set(null); this.cliente.set(''); this.errorCliente.set('');
    this.intento = null; this.guardado = false; this.form.reset(); this.cargando.set(false); this.guardando.set(false);
    this.bloqueado.set(false); this.reintentable.set(false); this.error.set(''); this.aviso.set('');
  }
  perfilPermitido(): boolean { return this.api.perfilPermitido(this.tipo); }
  permitido(): boolean { const g = this.base(); return !!g && this.api.permitido(this.tipo, g); }
  hayCambios(): boolean { return this.tipo === 'anulacion' || (!!this.base() && importeCanonico(this.form.controls.nuevoImporte.value) !== this.base()!.importeVigente); }
  consultar(comparar = false): void {
    const id = this.id(); if (!id || !this.perfilPermitido() || this.cargando() || this.guardando()) return;
    if (comparar) this.actuales.set(null);
    this.cargando.set(true);
    this.lectura = this.api.obtener(id, this.tipo).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.cargando.set(false))).subscribe({
      next: guia => { if (comparar) this.actuales.set(guia); else { this.aplicar(guia); this.consultarCliente(); } },
      error: (e: unknown) => this.error.set(e instanceof HttpErrorResponse && e.status === 404 ? 'La guía no existe.' :
        e instanceof HttpErrorResponse && e.status === 403 ? 'No tienes permiso para consultar esta guía.' : 'No se pudo consultar la guía con sus importes exactos. Puedes reintentar la lectura.'),
    });
  }
  consultarCliente(): void {
    const g = this.base(); if (!g || !this.perfilPermitido()) return;
    this.lecturaCliente?.unsubscribe(); this.cliente.set(''); this.errorCliente.set('');
    this.lecturaCliente = this.clientes.obtener(g.clienteId).pipe(takeUntil(this.auth.alCerrar)).subscribe({
      next: c => { if (c?.id === g.clienteId && typeof c.nombre === 'string') this.cliente.set(c.nombre); else this.errorCliente.set('No se pudo interpretar el nombre del cliente.'); },
      error: () => this.errorCliente.set('No se pudo consultar el nombre del cliente.'),
    });
  }
  private aplicar(guia: GuiaFinanciera): void {
    this.base.set(guia); this.actuales.set(null); this.intento = null; this.bloqueado.set(false); this.reintentable.set(false);
    this.error.set(''); this.aviso.set(''); this.form.reset({ nuevoImporte: guia.importeVigente, motivo: '', confirmar: false });
  }
  usarActuales(): void {
    const g = this.actuales(); if (!g || this.guardando() || this.cargando()) return;
    if (window.confirm('Se descartarán el borrador y la clave anterior. Una lectura no descarta una operación todavía en proceso. Revisa el resultado antes de preparar otro envío. ¿Recargar el formulario?')) { this.aplicar(g); this.consultarCliente(); }
  }
  guardar(reintentar = false): void {
    if (!this.permitido() || this.guardando() || this.cargando() || this.guardado) return;
    if (reintentar ? !this.intento || !this.reintentable() : this.bloqueado()) return;
    if (!reintentar) {
      this.form.markAllAsTouched();
      if (this.form.invalid) { this.error.set('Revisa el importe, el motivo y la confirmación antes de guardar.'); return; }
      if (!this.hayCambios()) { this.aviso.set('El importe no cambió. No se envió ninguna corrección.'); return; }
      const comando: ComandoGuia = { version: this.base()!.version, motivo: this.form.controls.motivo.value.trim() };
      if (this.tipo === 'importe') comando.nuevoImporte = importeCanonico(this.form.controls.nuevoImporte.value)!;
      this.intento = { base: { ...this.base()! }, comando: Object.freeze(comando), clave: crypto.randomUUID() };
    }
    const intento = this.intento!;
    this.error.set(''); this.aviso.set(''); this.actuales.set(null); this.bloqueado.set(true); this.reintentable.set(false); this.guardando.set(true);
    this.escritura = this.api.ejecutar(this.tipo, intento.base, intento.comando, intento.clave).pipe(
      takeUntil(this.auth.alCerrar), finalize(() => this.guardando.set(false))).subscribe({
      next: () => { this.guardado = true; void this.router.navigateByUrl(`/app/guias/${intento.base.id}`); },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        const status = e instanceof HttpErrorResponse ? e.status : -1;
        // responseType text conserva el error HTTP como texto, sin reproducirlo en la interfaz.
        let codigo = ''; if (e instanceof HttpErrorResponse) { try { codigo = (typeof e.error === 'string' ? JSON.parse(e.error) : e.error)?.codigo; } catch {} }
        const csrf = status === 403 && codigo === 'CSRF_INVALIDO';
        this.error.set(status === 400 ? 'El servidor rechazó los datos. Revisa el importe y el motivo.' :
          status === 401 ? 'La sesión venció. Inicia sesión nuevamente.' :
          status === 403 ? csrf ? 'La protección CSRF fue rechazada. Puedes reintentar expresamente con un token renovado.' : 'No tienes permiso para realizar esta operación.' :
          status === 404 ? 'La guía ya no está disponible.' :
          status === 409 ? 'Existe un conflicto de versión, estado, idempotencia u otra regla de negocio. El vendedor también tiene restricciones por antecedentes de aplicaciones. Conservamos tu borrador: consulta el estado actual antes de decidir.' :
          'No se pudo confirmar el resultado. La operación podría haberse guardado. Consulta sin reenviar o reintenta expresamente el mismo envío.');
        if (status === 400) { this.intento = null; this.bloqueado.set(false); }
        this.reintentable.set(status === 0 || status === -1 || status >= 500 || status === 409 || csrf);
      },
    });
  }
  cancelar(): void { if (!this.guardando()) void this.router.navigateByUrl(this.id() ? `/app/guias/${this.id()}` : '/app/guias'); }
  private borrador(): boolean { return !!this.base() && ((this.tipo === 'importe' && this.hayCambios()) || !!this.form.controls.motivo.value || this.form.controls.confirmar.value); }
  puedeSalir(): boolean {
    if (!this.auth.estaAutenticado() || this.guardado) return true;
    if (this.guardando()) { this.aviso.set('Espera a que termine el envío antes de salir.'); return false; }
    if (this.intento) return window.confirm('El envío pudo procesarse. Salir no revierte cambios y perderás la clave local de recuperación. ¿Salir de todos modos?');
    return !this.borrador() || window.confirm('Tienes cambios sin guardar. ¿Descartarlos y salir?');
  }
  @HostListener('window:beforeunload', ['$event']) antesDeSalir(evento: BeforeUnloadEvent): void {
    if (this.auth.estaAutenticado() && !this.guardado && (this.guardando() || this.intento || this.borrador())) { evento.preventDefault(); evento.returnValue = ''; }
  }
}
