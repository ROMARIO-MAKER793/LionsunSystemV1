import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, CanDeactivateFn, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, distinctUntilChanged, finalize, map, takeUntil } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { fechaLima, rangoValido } from '../inicio/periodo';
import { GuiasService } from './guias.service';
import type { GuiaDetalle } from './guia-detalle.model';
import { CorreccionGuia, cambiosGuia } from './correccion-guia.model';

@Component({ selector: 'app-guia-correccion', imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './guia-correccion.html', styleUrl: './guia-correccion.css' })
export class CorreccionDeGuia {
  private readonly api = inject(GuiasService);
  private readonly auth = inject(AutenticacionService);
  private readonly ruta = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private lectura?: Subscription;
  private escritura?: Subscription;
  private intento: { clave: string; cuerpo: Readonly<CorreccionGuia>; base: GuiaDetalle } | null = null;
  private guardado = false;
  readonly id = signal<number | null>(null);
  readonly base = signal<GuiaDetalle | null>(null);
  readonly actuales = signal<GuiaDetalle | null>(null);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly bloqueado = signal(false);
  readonly reintentable = signal(false);
  readonly error = signal('');
  readonly aviso = signal('');
  readonly form = new FormGroup({
    cantidadDocenas: new FormControl('', { nonNullable: true, validators: [(c: AbstractControl) =>
      (c.value === '' && this.base()?.cantidadDocenas === null) ||
      (/^[0-9]+$/.test(c.value) && Number.isSafeInteger(Number(c.value)) && Number(c.value) > 0 && Number(c.value) <= 2147483647) ? null : { docenas: true }] }),
    fechaEntrega: new FormControl('', { nonNullable: true, validators: [(c: AbstractControl) =>
      rangoValido({ desde: c.value, hasta: c.value }) && c.value <= fechaLima() ? null : { fecha: true }] }),
    observaciones: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000)] }),
    motivo: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(1000), (c: AbstractControl) => c.value.trim() ? null : { obligatorio: true }] }),
    confirmar: new FormControl(false, { nonNullable: true, validators: [Validators.requiredTrue] }),
  });
  constructor() {
    inject(DestroyRef).onDestroy(() => { this.lectura?.unsubscribe(); this.escritura?.unsubscribe(); });
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.limpiar(); this.id.set(null); this.error.set('La sesión terminó. Inicia sesión nuevamente.');
    });
    this.ruta.paramMap.pipe(map(p => p.get('id')), distinctUntilChanged(), takeUntilDestroyed()).subscribe(texto => {
      this.limpiar();
      const id = texto && /^[1-9]\d*$/.test(texto) ? Number(texto) : 0;
      this.id.set(Number.isSafeInteger(id) && id > 0 && id <= 2147483647 ? id : null);
      if (!this.id()) this.error.set('El identificador de la guía no es válido.');
      else if (this.api.puedeCrear()) this.consultar();
    });
  }
  private limpiar(): void {
    this.lectura?.unsubscribe(); this.escritura?.unsubscribe(); this.intento = null; this.guardado = false;
    this.base.set(null); this.actuales.set(null); this.cargando.set(false); this.guardando.set(false);
    this.bloqueado.set(false); this.reintentable.set(false); this.error.set(''); this.aviso.set(''); this.form.reset();
  }
  permitido(): boolean { const g = this.base(); return !!g && this.api.puedeCorregir(g); }
  hayCambios(): boolean {
    const g = this.base(); if (!g) return false;
    return Object.keys(cambiosGuia(g, this.form.getRawValue())).length > 0 ||
      (this.form.controls.cantidadDocenas.value === '' && g.cantidadDocenas !== null);
  }
  consultar(comparar = false): void {
    const id = this.id(); if (!id || !this.auth.estaAutenticado() || !this.api.puedeCrear() || this.cargando() || this.guardando()) return;
    this.cargando.set(true);
    this.lectura = this.api.obtener(id).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.cargando.set(false))).subscribe({
      next: guia => {
        if (!((guia.cantidadDocenas === null || (Number.isInteger(guia.cantidadDocenas) && guia.cantidadDocenas! > 0 && guia.cantidadDocenas! <= 2147483647)) &&
            (guia.observaciones === null || typeof guia.observaciones === 'string'))) {
          this.error.set('No se pudieron interpretar los datos editables de la guía. Reintenta la lectura.'); return;
        }
        if (comparar) this.actuales.set(guia); else this.aplicar(guia);
      },
      error: (e: unknown) => this.error.set(e instanceof HttpErrorResponse && e.status === 404 ? 'La guía no existe.' :
        e instanceof HttpErrorResponse && e.status === 403 ? 'No tienes permiso para consultar esta guía.' : 'No se pudo consultar la guía. Puedes reintentar la lectura.'),
    });
  }
  private aplicar(guia: GuiaDetalle): void {
    this.base.set(guia); this.actuales.set(null); this.intento = null; this.bloqueado.set(false); this.reintentable.set(false);
    this.error.set(''); this.aviso.set('');
    this.form.reset({ cantidadDocenas: guia.cantidadDocenas === null ? '' : String(guia.cantidadDocenas), fechaEntrega: guia.fechaEntrega,
      observaciones: guia.observaciones ?? '', motivo: '', confirmar: false });
  }
  usarActuales(): void {
    const guia = this.actuales();
    if (!guia || this.guardando() || this.cargando()) return;
    if (window.confirm('Se descartarán el borrador y la clave del intento anterior. Una consulta no descarta una operación todavía en proceso. Revisa el resultado antes de preparar otra corrección. ¿Recargar el formulario?')) this.aplicar(guia);
  }
  guardar(reintentar = false): void {
    if (!this.permitido() || this.guardando() || this.cargando() || this.guardado) return;
    if (reintentar ? !this.intento || !this.reintentable() : this.bloqueado()) return;
    if (!reintentar) {
      if (!this.hayCambios()) { this.aviso.set('No hay cambios en los datos de la guía.'); return; }
      this.form.markAllAsTouched();
      if (this.form.invalid) { this.error.set('Revisa los campos, el motivo y la confirmación antes de guardar.'); return; }
      const base = this.base()!;
      this.intento = { clave: crypto.randomUUID(), base: { ...base }, cuerpo: Object.freeze({ version: base.version,
        motivo: this.form.controls.motivo.value.trim(), ...cambiosGuia(base, this.form.getRawValue()) }) };
    }
    const intento = this.intento!;
    this.error.set(''); this.aviso.set(''); this.actuales.set(null); this.bloqueado.set(true); this.reintentable.set(false); this.guardando.set(true);
    this.escritura = this.api.corregir(intento.base, intento.cuerpo, intento.clave).pipe(
      takeUntil(this.auth.alCerrar), finalize(() => this.guardando.set(false))).subscribe({
      next: () => { this.guardado = true; void this.router.navigateByUrl(`/app/guias/${intento.base.id}`); },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        const status = e instanceof HttpErrorResponse ? e.status : -1;
        const csrf = e instanceof HttpErrorResponse && e.error?.codigo === 'CSRF_INVALIDO';
        this.error.set(status === 400 ? 'El servidor rechazó los datos. Revisa los campos y el motivo.' :
          status === 401 ? 'La sesión venció. Inicia sesión nuevamente.' :
          status === 403 ? csrf ? 'La protección CSRF fue rechazada. Puedes reintentar expresamente el mismo envío con un token renovado.' : 'No tienes permiso para corregir esta guía.' :
          status === 404 ? 'La guía ya no está disponible.' :
          status === 409 ? 'Existe un conflicto de versión, idempotencia u otra regla de negocio, incluidos antecedentes de aplicaciones aunque su neto sea cero. Conservamos tu borrador. Consulta la guía actual antes de decidir.' :
          'No se pudo confirmar el resultado. La corrección podría haberse guardado. Consulta sin reenviar o reintenta expresamente el mismo envío.');
        if (status === 400) { this.intento = null; this.bloqueado.set(false); }
        this.reintentable.set(status === 0 || status === -1 || status >= 500 || status === 409 || (status === 403 && csrf));
      },
    });
  }
  cancelar(): void { if (!this.guardando()) void this.router.navigateByUrl(this.id() ? `/app/guias/${this.id()}` : '/app/guias'); }
  puedeSalir(): boolean {
    if (!this.auth.estaAutenticado() || this.guardado) return true;
    if (this.guardando()) { this.aviso.set('Espera a que termine el envío antes de salir.'); return false; }
    if (this.intento) return window.confirm('El envío pudo haberse procesado. Salir no revierte cambios y perderás la clave local para recuperar su confirmación. ¿Salir de todos modos?');
    return !(this.hayCambios() || this.form.controls.motivo.value) || window.confirm('Tienes cambios sin guardar. ¿Descartarlos y salir?');
  }
  @HostListener('window:beforeunload', ['$event']) antesDeSalir(evento: BeforeUnloadEvent): void {
    if (this.auth.estaAutenticado() && !this.guardado && (this.guardando() || this.intento || this.hayCambios() || this.form.controls.motivo.value)) {
      evento.preventDefault(); evento.returnValue = '';
    }
  }
}
export const correccionGuiaGuard: CanDeactivateFn<CorreccionDeGuia> = componente => componente.puedeSalir();
