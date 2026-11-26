import { Component, DestroyRef, WritableSignal, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, Subscription } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Deudores, InicioService, Movimientos, Resumen } from './inicio.service';
import { Periodo, Rango, rangoPeriodo, rangoValido } from './periodo';

interface Estado<T> { cargando: boolean; dato: T | null; error: string; codigo: number }
const inicial = <T>(): Estado<T> => ({ cargando: false, dato: null, error: '', codigo: 0 });
@Component({
  selector: 'app-inicio', imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './inicio.html', styleUrl: './inicio.css',
})
export class Inicio {
  readonly auth = inject(AutenticacionService);
  private readonly api = inject(InicioService);
  private readonly peticiones = { resumen: new Subscription(), deudores: new Subscription(), movimientos: new Subscription() };
  private ultimoRango = '';
  private periodoSolicitadoEn = 0;
  private deudoresRecibidosEn = 0;
  // Solo instantaneas de esta pantalla/sesion; no hay cache persistente ni por rangos.
  private readonly vigenciaPeriodoMs = 15_000;
  private readonly vigenciaDeudoresMs = 30_000;
  readonly resumen = signal(inicial<Resumen>());
  readonly deudores = signal(inicial<Deudores>());
  readonly movimientos = signal(inicial<Movimientos>());
  readonly etiquetas: Record<string, string> = { DIAS_0_30: '0 a 30 días', DIAS_31_60: '31 a 60 días', DIAS_61_90: '61 a 90 días', MAS_90: 'Más de 90 días' };
  periodo: Periodo = 'mes';
  readonly periodos: { valor: Periodo; nombre: string }[] = [
    { valor: 'hoy', nombre: 'Hoy' }, { valor: 'ayer', nombre: 'Ayer' },
    { valor: 'semana', nombre: '7 días' }, { valor: 'mes', nombre: 'Este mes' },
    { valor: 'personalizado', nombre: 'Fechas' },
  ];
  seleccionarPeriodo(periodo: Periodo): void { this.periodo = periodo; this.cambiarPeriodo(); }
  rango: Rango = rangoPeriodo('mes');
  aplicado: Rango = { ...this.rango };
  validacion = '';
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelar());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.cancelar(); this.ultimoRango = ''; this.deudoresRecibidosEn = 0;
      this.resumen.set(inicial()); this.deudores.set(inicial()); this.movimientos.set(inicial());
    });
    this.api.datosInvalidados.pipe(takeUntilDestroyed()).subscribe(() => this.cargar());
    this.cargar(false);
  }
  financiero(): boolean { return ['ADMINISTRADOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? ''); }
  cambiarPeriodo(): void {
    this.validacion = '';
    if (this.periodo !== 'personalizado') { this.rango = rangoPeriodo(this.periodo); this.aplicar(); }
  }
  aplicar(): void {
    this.validacion = rangoValido(this.rango) ? '' : 'Selecciona fechas válidas; Desde debe ser anterior o igual a Hasta.';
    if (this.validacion) return;
    this.aplicado = { ...this.rango };
    this.cargar(false);
  }
  cargar(forzar = true): void {
    if (!this.auth.estaAutenticado() || !this.financiero()) return;
    const ahora = Date.now();
    const clave = `${this.aplicado.desde}/${this.aplicado.hasta}`;
    const mismoPeriodoVigente = this.ultimoRango === clave && (
      this.resumen().cargando || this.movimientos().cargando ||
      (this.resumen().dato && this.movimientos().dato && ahora - this.periodoSolicitadoEn < this.vigenciaPeriodoMs));
    if (forzar || !mismoPeriodoVigente) {
      this.ultimoRango = clave; this.periodoSolicitadoEn = ahora;
      this.leer('resumen', this.api.resumen(this.aplicado), this.resumen);
      this.leer('movimientos', this.api.movimientos(this.aplicado), this.movimientos);
    }
    // El saldo actual no depende del filtro. Conservar incluso la peticion en curso.
    if (forzar || (!this.deudores().cargando && (!this.deudores().dato || ahora - this.deudoresRecibidosEn >= this.vigenciaDeudoresMs))) {
      this.leer('deudores', this.api.deudores(), this.deudores);
    }
  }
  reintentar(): void {
    if (!this.auth.estaAutenticado() || !this.financiero()) return;
    if (this.resumen().error) this.leer('resumen', this.api.resumen(this.aplicado), this.resumen);
    if (this.movimientos().error) this.leer('movimientos', this.api.movimientos(this.aplicado), this.movimientos);
    if (this.deudores().error) this.leer('deudores', this.api.deudores(), this.deudores);
  }
  private cancelar(): void { Object.values(this.peticiones).forEach(p => p.unsubscribe()); }
  private leer<T>(seccion: keyof typeof this.peticiones, consulta: Observable<T>, estado: WritableSignal<Estado<T>>): void {
    this.peticiones[seccion].unsubscribe();
    estado.set({ ...inicial<T>(), cargando: true });
    this.peticiones[seccion] = consulta.subscribe({
      next: dato => {
        if (seccion === 'deudores') this.deudoresRecibidosEn = Date.now();
        estado.set({ cargando: false, dato, error: '', codigo: 0 });
      },
      error: (e: unknown) => {
        const codigo = e instanceof HttpErrorResponse ? e.status : -1;
        const error = codigo === 401 ? 'Sesión sin credenciales válidas. Vuelve a iniciar sesión.' :
          codigo === 403 ? 'Permisos insuficientes para consultar esta información.' :
          codigo === 0 ? 'No se pudo conectar con Lionsun. Revisa la conexión.' :
          codigo === 400 ? 'El servidor rechazó el período solicitado. Revisa las fechas.' :
          codigo === 503 ? 'La información no está disponible temporalmente.' : 'No se pudo obtener la información.';
        estado.set({ cargando: false, dato: null, error, codigo });
      },
    });
  }
}
