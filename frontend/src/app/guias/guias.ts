import { Component, DestroyRef, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icono } from '../shared/icono';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, map } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { GuiaCliente } from '../clientes/ficha-cliente.model';
import { GuiasService, ConsultaGuias, consultaInicial } from './guias.service';

@Component({ selector: 'app-guias', imports: [FormsModule, CurrencyPipe, DatePipe, RouterLink, Icono],
  templateUrl: './guias.html', styleUrl: './guias.css' })
export class Guias {
  private readonly api = inject(GuiasService);
  private readonly clientesApi = inject(ClientesService);
  private readonly auth = inject(AutenticacionService);
  private guiaPeticion?: Subscription;
  private nombrePeticion?: Subscription;
  private clientesPeticion?: Subscription;
  private clave = '';
  private claveClientes = '';
  readonly consulta = signal<ConsultaGuias>(this.api.recuperar());
  numero = this.consulta().numero;
  nombreCliente = '';
  readonly filas = signal<GuiaCliente[]>([]);
  readonly cliente = signal<Cliente | null>(null);
  readonly cargando = signal(false);
  readonly consultado = signal(false);
  readonly error = signal('');
  readonly codigo = signal(0);
  readonly validacion = signal('');
  readonly hasNext = signal(false);
  readonly nombreCargando = signal(false);
  readonly nombreError = signal('');
  readonly nombreCodigo = signal(0);
  readonly clientes = signal<Cliente[]>([]);
  readonly clientesCargando = signal(false);
  readonly clientesConsultados = signal(false);
  readonly clientesError = signal('');
  readonly clientesCodigo = signal(0);
  readonly clientesPagina = signal(0);
  readonly nombreAplicado = signal('');
  constructor() {
    inject(DestroyRef).onDestroy(() => this.cancelar());
    this.auth.alCerrar.pipe(takeUntilDestroyed()).subscribe(() => {
      this.consulta.set(consultaInicial());
      this.limpiar(); this.error.set('La sesión terminó. Inicia sesión para consultar guías.'); this.codigo.set(401);
    });
    if (!this.auth.estaAutenticado()) { this.error.set('Inicia sesión para consultar guías.'); this.codigo.set(401); return; }
    const c = this.consulta();
    if (c.modo === 'numero' && c.numero) this.cargar();
    if (c.modo === 'cliente' && c.clienteId) { this.cargarNombre(c.clienteId); this.cargar(); }
  }
  private cancelar(): void { this.guiaPeticion?.unsubscribe(); this.nombrePeticion?.unsubscribe(); this.clientesPeticion?.unsubscribe(); }
  puedeCrear(): boolean { return this.api.puedeCrear(); }
  limpiar(): void {
    const modo = this.consulta().modo;
    this.cancelar(); this.clave = ''; this.claveClientes = ''; this.numero = ''; this.nombreCliente = '';
    this.consulta.set({ ...consultaInicial(), modo }); this.api.recordar(this.consulta());
    this.filas.set([]); this.cliente.set(null); this.cargando.set(false); this.consultado.set(false);
    this.error.set(''); this.codigo.set(0); this.validacion.set(''); this.hasNext.set(false);
    this.nombreCargando.set(false); this.nombreError.set(''); this.nombreCodigo.set(0);
    this.clientes.set([]); this.clientesCargando.set(false); this.clientesConsultados.set(false);
    this.clientesError.set(''); this.clientesCodigo.set(0); this.clientesPagina.set(0); this.nombreAplicado.set('');
  }
  elegirModo(modo: ConsultaGuias['modo']): void {
    if (modo === this.consulta().modo) return;
    this.limpiar(); this.consulta.update(c => ({ ...c, modo })); this.api.recordar(this.consulta());
  }
  buscarNumero(): void {
    const numero = this.numero.trim();
    if (!/^[0-9]{6}$/.test(numero)) {
      this.guiaPeticion?.unsubscribe(); this.nombrePeticion?.unsubscribe(); this.clave = '';
      this.filas.set([]); this.cliente.set(null); this.cargando.set(false); this.nombreCargando.set(false);
      this.error.set(''); this.nombreError.set(''); this.consultado.set(false);
      this.consulta.set({ ...consultaInicial(), modo: 'numero' }); this.api.recordar(this.consulta());
      this.validacion.set('Escribe los seis dígitos del número de guía, incluidos los ceros iniciales.'); return;
    }
    this.consulta.set({ modo: 'numero', numero, clienteId: null, page: 0 }); this.cargar();
  }
  buscarClientes(page = 0, forzar = false, usarAplicado = false): void {
    if (!this.auth.estaAutenticado()) return;
    const nombre = usarAplicado ? this.nombreAplicado() : this.nombreCliente.trim();
    const clave = `${nombre}/${page}`;
    if (!forzar && clave === this.claveClientes) return;
    this.clientesPeticion?.unsubscribe(); this.claveClientes = clave; this.nombreAplicado.set(nombre); this.clientesPagina.set(page);
    this.clientes.set([]); this.clientesCargando.set(true); this.clientesConsultados.set(false); this.clientesError.set(''); this.clientesCodigo.set(0);
    this.clientesPeticion = this.clientesApi.listar({ page, size: 20, nombre, dni: '' }).subscribe({
      next: clientes => { this.clientes.set(clientes); this.clientesCargando.set(false); this.clientesConsultados.set(true); },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        this.clientesCargando.set(false); this.claveClientes = '';
        this.clientesCodigo.set(e instanceof HttpErrorResponse ? e.status : -1);
        this.clientesError.set(this.mensaje(this.clientesCodigo()));
      },
    });
  }
  paginaClientes(delta: number): void {
    if (this.clientesCargando() || this.clientesError() || (delta > 0 && this.clientes().length < 20)) return;
    const page = this.clientesPagina() + delta;
    if (page >= 0) this.buscarClientes(page, false, true);
  }
  seleccionar(cliente: Cliente): void {
    this.nombrePeticion?.unsubscribe(); this.nombreCargando.set(false); this.nombreError.set(''); this.cliente.set(cliente);
    this.consulta.set({ modo: 'cliente', numero: '', clienteId: cliente.id, page: 0 }); this.cargar();
  }
  pagina(delta: number): void {
    if (this.cargando() || this.error() || this.consulta().modo !== 'cliente' || (delta > 0 && !this.hasNext())) return;
    const page = this.consulta().page + delta;
    if (page >= 0) { this.consulta.update(c => ({ ...c, page })); this.cargar(); }
  }
  actualizar(): void {
    if (this.cargando()) return;
    const c = this.consulta();
    if (c.modo === 'cliente' && c.clienteId) this.cargarNombre(c.clienteId);
    this.cargar(true);
  }
  cargar(forzar = false): void {
    if (!this.auth.estaAutenticado()) return;
    const c = this.consulta();
    if (c.modo === 'numero' ? !/^[0-9]{6}$/.test(c.numero) : !c.clienteId) return;
    const clave = JSON.stringify(c);
    if (clave === this.clave && (!forzar || this.cargando())) return;
    this.guiaPeticion?.unsubscribe();
    if (c.modo === 'numero') { this.nombrePeticion?.unsubscribe(); this.cliente.set(null); this.nombreError.set(''); this.nombreCargando.set(false); }
    this.clave = clave; this.api.recordar(c); this.cargando.set(true); this.consultado.set(false);
    this.filas.set([]); this.error.set(''); this.codigo.set(0); this.validacion.set(''); this.hasNext.set(false);
    const fuente = c.modo === 'numero' ? this.api.porNumero(c.numero).pipe(map(g => ({ content: [g], hasNext: false }))) : this.api.porCliente(c.clienteId!, c.page);
    this.guiaPeticion = fuente.subscribe({
      next: pagina => {
        this.filas.set(pagina.content); this.hasNext.set(pagina.hasNext); this.cargando.set(false); this.consultado.set(true);
        if (c.modo === 'numero') this.cargarNombre(pagina.content[0].clienteId);
      },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        this.cargando.set(false); this.consultado.set(true);
        const codigo = e instanceof HttpErrorResponse ? e.status : -1;
        if (codigo === 404 && c.modo === 'numero') return;
        this.clave = ''; this.codigo.set(codigo); this.error.set(this.mensaje(codigo));
      },
    });
  }
  cargarNombre(id: number): void {
    this.nombrePeticion?.unsubscribe(); this.nombreCargando.set(true); this.nombreError.set(''); this.nombreCodigo.set(0);
    this.nombrePeticion = this.clientesApi.obtener(id).subscribe({
      next: cliente => {
        this.nombreCargando.set(false);
        if (cliente?.id !== id || typeof cliente.nombre !== 'string') { this.cliente.set(null); this.nombreError.set('No se pudo interpretar el nombre del cliente. Se muestra su ID.'); return; }
        this.cliente.set({ id: cliente.id, nombre: cliente.nombre, documento: cliente.documento, activo: cliente.activo });
      },
      error: (e: unknown) => {
        if (!this.auth.estaAutenticado()) return;
        this.nombreCargando.set(false); this.cliente.set(null); this.nombreCodigo.set(e instanceof HttpErrorResponse ? e.status : -1);
        this.nombreError.set('No se pudo consultar el nombre del cliente. Se muestra el ID recibido.');
      },
    });
  }
  reintentarNombre(): void {
    const id = this.consulta().clienteId ?? this.filas()[0]?.clienteId;
    if (id && !this.nombreCargando()) this.cargarNombre(id);
  }
  private mensaje(codigo: number): string {
    return codigo === 401 ? 'La sesión venció. Inicia sesión nuevamente.' : codigo === 403 ? 'No tienes permisos para realizar esta consulta.' :
      codigo === 404 ? 'El cliente consultado no está disponible.' : codigo === 400 ? 'El servidor rechazó los parámetros de búsqueda.' :
      codigo === 0 ? 'No se pudo conectar con Lionsun. Revisa la conexión.' : 'No se pudo obtener la información. Puedes reintentar la consulta.';
  }
}
