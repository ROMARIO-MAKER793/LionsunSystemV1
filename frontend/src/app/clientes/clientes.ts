import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService, ConsultaClientes } from './clientes.service';
import { Icono } from '../shared/icono';
import { EstadoCliente } from '../shared/estado-cliente';

@Component({ selector: 'app-clientes', imports: [FormsModule, RouterLink, Icono, EstadoCliente], templateUrl: './clientes.html', styleUrl: './clientes.css' })
export class Clientes {
  private readonly api = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private peticion?: Subscription;
  private clave = '';
  readonly consulta = signal<ConsultaClientes>(this.api.recuperarConsulta());
  nombre = this.consulta().nombre;
  documento = this.consulta().dni;
  tamano = this.consulta().size;
  readonly filas = signal<Cliente[]>([]);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly codigo = signal(0);
  readonly siguiente = computed(() => !this.cargando() && !this.error() && this.filas().length === this.consulta().size);
  constructor() {
    inject(DestroyRef).onDestroy(() => this.peticion?.unsubscribe());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.peticion?.unsubscribe(); this.filas.set([]); this.cargando.set(false); this.clave = '';
      this.error.set('La sesión terminó. Inicia sesión para consultar clientes.'); this.codigo.set(401);
      this.nombre = ''; this.documento = ''; this.tamano = 20;
      this.consulta.set({ page: 0, size: 20, nombre: '', dni: '' });
    });
    this.cargar();
  }
  buscar(): void {
    this.consulta.set({ page: 0, size: this.tamano, nombre: this.nombre.trim(), dni: this.documento.trim() });
    this.cargar();
  }
  limpiarBusqueda(): void { this.nombre = ''; this.documento = ''; this.buscar(); }
  puedeCrear(): boolean { return this.api.puedeEditar(); }
  pagina(delta: number): void {
    if (this.cargando() || this.error() || (delta > 0 && !this.siguiente())) return;
    const page = this.consulta().page + delta;
    if (page < 0) return;
    this.consulta.update(c => ({ ...c, page })); this.cargar();
  }
  cargar(forzar = false): void {
    if (!this.auth.estaAutenticado()) {
      this.filas.set([]); this.error.set('Inicia sesión para consultar clientes.'); this.codigo.set(401); return;
    }
    const consulta = this.consulta(); const clave = JSON.stringify(consulta);
    this.api.recordarConsulta(consulta);
    if (!forzar && clave === this.clave) return;
    this.peticion?.unsubscribe(); this.clave = clave;
    this.filas.set([]); this.error.set(''); this.codigo.set(0); this.cargando.set(true);
    this.peticion = this.api.listar(consulta).subscribe({
      next: filas => { this.filas.set(filas); this.cargando.set(false); },
      error: (e: unknown) => {
        this.cargando.set(false); this.filas.set([]); this.clave = '';
        const codigo = e instanceof HttpErrorResponse ? e.status : -1;
        this.codigo.set(codigo);
        this.error.set(codigo === 401 ? 'La sesión venció. Inicia sesión nuevamente.' :
          codigo === 403 ? 'No tienes permisos para consultar clientes.' :
          codigo === 0 ? 'No se pudo conectar con Lionsun. Revisa la conexión.' :
          codigo === 400 ? 'El servidor rechazó la búsqueda. Revisa los filtros.' : 'No se pudo obtener el listado de clientes.');
      },
    });
  }
}
