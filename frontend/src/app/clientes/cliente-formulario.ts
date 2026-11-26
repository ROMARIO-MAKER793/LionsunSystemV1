import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, CanDeactivateFn, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, distinctUntilChanged, finalize, map, takeUntil } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { ClientesService } from './clientes.service';
import type { ClienteDetalle } from './ficha-cliente.model';
import type { DatosCliente, EdicionCliente, EstadoCliente } from './cliente-escritura.model';

type Modo = 'crear' | 'editar' | 'estado';
type Intento = { clave: string; cuerpo: DatosCliente | EdicionCliente | EstadoCliente };
const obligatorio = (control: AbstractControl): ValidationErrors | null =>
  typeof control.value === 'string' && control.value.trim().length ? null : { obligatorio: true };
const opcional = (valor: string): string | null => valor.trim() || null;

@Component({ selector: 'app-cliente-formulario', imports: [ReactiveFormsModule],
  templateUrl: './cliente-formulario.html', styleUrl: './cliente-formulario.css' })
export class ClienteFormulario {
  private readonly api = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);
  private lectura?: Subscription;
  private escritura?: Subscription;
  private intento: Intento | null = null;
  private guardado = false;
  readonly modo: Modo = this.ruta.snapshot.data['modo'];
  readonly base = signal<ClienteDetalle | null>(null);
  readonly actuales = signal<ClienteDetalle | null>(null);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly error = signal('');
  readonly aviso = signal('');
  readonly bloqueado = signal(false);
  readonly reintentable = signal(false);
  readonly codigo = signal(0);
  readonly form = new FormGroup({
    nombre: new FormControl('', { nonNullable: true, validators: [obligatorio, Validators.maxLength(100)] }),
    documento: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(20)] }),
    telefono: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(20)] }),
    direccion: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(150)] }),
    motivo: new FormControl('', { nonNullable: true }),
    confirmar: new FormControl(false, { nonNullable: true }),
  });
  constructor() {
    if (this.modo !== 'crear') this.form.controls.motivo.setValidators([obligatorio, Validators.maxLength(1000)]);
    if (this.modo === 'estado') this.form.controls.confirmar.setValidators(Validators.requiredTrue);
    inject(DestroyRef).onDestroy(() => { this.lectura?.unsubscribe(); this.escritura?.unsubscribe(); });
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.lectura?.unsubscribe(); this.escritura?.unsubscribe(); this.base.set(null); this.actuales.set(null);
      this.intento = null; this.form.reset(); this.cargando.set(false); this.guardando.set(false);
      this.error.set('La sesión terminó. Inicia sesión nuevamente.');
    });
    this.ruta.paramMap.pipe(map(p => p.get('id')), distinctUntilChanged(), takeUntilDestroyed()).subscribe(() => {
      this.lectura?.unsubscribe(); this.base.set(null); this.actuales.set(null); this.intento = null; this.guardado = false;
      this.cargando.set(false); this.bloqueado.set(false); this.reintentable.set(false); this.codigo.set(0); this.error.set(''); this.aviso.set(''); this.form.reset();
      if (!this.permitido()) { this.error.set('No tienes permisos para gestionar clientes.'); return; }
      if (this.modo !== 'crear') this.cargar();
    });
  }
  permitido(): boolean { return this.auth.estaAutenticado() && (this.modo === 'estado' ? this.api.puedeCambiarEstado() : this.api.puedeEditar()); }
  private datos(): DatosCliente {
    const valor = this.form.getRawValue();
    return { nombre: valor.nombre.trim(), documento: opcional(valor.documento), telefono: opcional(valor.telefono), direccion: opcional(valor.direccion) };
  }
  hayCambios(): boolean {
    if (this.modo === 'estado') return true;
    const datos = this.datos(), base = this.base();
    return this.modo === 'crear' ? Object.values(datos).some(Boolean) : !!base &&
      (datos.nombre !== base.nombre || datos.documento !== base.documento || datos.telefono !== base.telefono || datos.direccion !== base.direccion);
  }
  private aplicar(cliente: ClienteDetalle): void {
    this.base.set(cliente); this.actuales.set(null); this.intento = null; this.bloqueado.set(false); this.reintentable.set(false); this.codigo.set(0);
    this.form.reset({ nombre: cliente.nombre, documento: cliente.documento ?? '', telefono: cliente.telefono ?? '', direccion: cliente.direccion ?? '', motivo: '', confirmar: false });
    this.error.set(''); this.aviso.set('');
  }
  cargar(comparar = false): void {
    if (!this.permitido() || this.cargando() || this.guardando()) return;
    const texto = this.ruta.snapshot.paramMap.get('id') ?? '';
    const id = Number(texto);
    if (!/^[1-9]\d*$/.test(texto) || !Number.isSafeInteger(id) || id > 2147483647) { this.error.set('El identificador del cliente no es válido.'); return; }
    this.lectura?.unsubscribe(); this.cargando.set(true);
    this.lectura = this.api.obtener(id).pipe(takeUntil(this.auth.alCerrar), finalize(() => this.cargando.set(false))).subscribe({
      next: cliente => {
        if (!cliente || cliente.id !== id || !Number.isSafeInteger(cliente.version) || cliente.version < 0 || typeof cliente.activo !== 'boolean' ||
            typeof cliente.nombre !== 'string' || ![cliente.documento, cliente.telefono, cliente.direccion].every(v => v === null || typeof v === 'string')) {
          this.error.set('No se pudieron interpretar los datos del cliente.'); return;
        }
        if (comparar) this.actuales.set(cliente); else this.aplicar(cliente);
      },
      error: (e: unknown) => this.error.set(e instanceof HttpErrorResponse && e.status === 404 ? 'El cliente no existe.' :
        e instanceof HttpErrorResponse && e.status === 403 ? 'No tienes permisos para consultar este cliente.' : 'No se pudo consultar el cliente. Puedes reintentar la lectura.'),
    });
  }
  usarActuales(): void {
    const cliente = this.actuales();
    if (cliente && window.confirm('Se reemplazará el formulario por los datos actuales y se descartarán tus cambios. ¿Continuar?')) this.aplicar(cliente);
  }
  guardar(reintentar = false): void {
    if (!this.permitido() || this.guardando() || this.cargando() || this.guardado) return;
    if (reintentar ? !this.intento || !this.reintentable() : this.bloqueado()) return;
    if (!reintentar) {
      if (this.modo !== 'crear' && !this.base()) return;
      this.aviso.set('');
      if (!this.hayCambios()) { this.aviso.set('No hay cambios en los datos del cliente.'); return; }
      this.form.markAllAsTouched();
      if (this.form.invalid) { this.error.set('Revisa los campos indicados antes de guardar.'); return; }
      const cuerpo = this.modo === 'crear' ? this.datos() : this.modo === 'editar' ?
        { ...this.datos(), version: this.base()!.version, motivo: this.form.controls.motivo.value.trim() } :
        { activo: !this.base()!.activo, version: this.base()!.version, motivo: this.form.controls.motivo.value.trim() };
      this.intento = { clave: crypto.randomUUID(), cuerpo: Object.freeze(cuerpo) };
    }
    const intento = this.intento!;
    this.error.set(''); this.codigo.set(0); this.reintentable.set(false); this.bloqueado.set(true); this.guardando.set(true);
    const envio = this.modo === 'crear' ? this.api.crear(intento.cuerpo as DatosCliente, intento.clave) : this.modo === 'editar' ?
      this.api.editar(this.base()!.id, intento.cuerpo as EdicionCliente, intento.clave) :
      this.api.cambiarEstado(this.base()!.id, intento.cuerpo as EstadoCliente, intento.clave);
    this.escritura = envio.pipe(takeUntil(this.auth.alCerrar), finalize(() => this.guardando.set(false))).subscribe({
      next: recibo => {
        this.guardado = true;
        this.api.confirmar(recibo.cliente.id, this.modo === 'crear' ? 'Cliente creado correctamente.' :
          this.modo === 'editar' ? 'Datos del cliente actualizados.' : recibo.cliente.activo ? 'Cliente reactivado.' : 'Cliente desactivado. Su historial se conserva.');
        void this.router.navigateByUrl(`/app/clientes/${recibo.cliente.id}`);
      },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        const status = e instanceof HttpErrorResponse ? e.status : -1;
        const csrf = e instanceof HttpErrorResponse && typeof e.error === 'object' && e.error?.codigo === 'CSRF_INVALIDO';
        this.codigo.set(status);
        this.error.set(status === 400 ? 'El servidor rechazó los datos. Revisa los campos y sus longitudes.' :
          status === 401 ? 'La sesión venció. Inicia sesión nuevamente.' :
          status === 403 ? csrf ? 'La protección CSRF fue rechazada. No se repitió el envío. Puedes reintentarlo expresamente con una protección renovada.' : 'No tienes permiso para guardar. No se repetirá el envío automáticamente.' :
          status === 409 ? 'Existe un conflicto de integridad, versión o idempotencia. Conservamos tu formulario. Consulta los datos actuales antes de cambiar el envío.' :
          status === 404 ? 'El cliente ya no está disponible.' : 'No se pudo confirmar el resultado. El cambio podría haberse guardado. Reintenta el mismo envío para recuperar su confirmación.');
        if (status === 400) { this.intento = null; this.bloqueado.set(false); }
        this.reintentable.set(status === 0 || status === -1 || status >= 500 || status === 409 || (status === 403 && csrf));
      },
    });
  }
  cancelar(): void { if (!this.guardando()) void this.router.navigateByUrl(this.base() ? `/app/clientes/${this.base()!.id}` : '/app/clientes'); }
  puedeSalir(): boolean {
    if (!this.auth.estaAutenticado() || this.guardado) return true;
    if (this.guardando()) { this.aviso.set('Espera a que termine el envío antes de salir.'); return false; }
    if (this.intento) return window.confirm('La solicitud pudo haber sido procesada. Salir no revierte cambios y perderás la clave local para recuperar el mismo envío. ¿Salir de todos modos?');
    const cambios = this.modo === 'estado' ? this.form.controls.motivo.value.trim() || this.form.controls.confirmar.value : this.hayCambios();
    return !cambios || window.confirm('Tienes cambios sin guardar. ¿Descartarlos y salir?');
  }
  @HostListener('window:beforeunload', ['$event']) antesDeSalir(evento: BeforeUnloadEvent): void {
    const cambios = this.modo === 'estado' ? this.form.controls.motivo.value.trim() || this.form.controls.confirmar.value : this.hayCambios();
    if (!this.guardado && this.auth.estaAutenticado() && (this.guardando() || this.intento || cambios)) {
      evento.preventDefault(); evento.returnValue = '';
    }
  }
}
export const clienteFormularioGuard: CanDeactivateFn<ClienteFormulario> = componente => componente.puedeSalir();
