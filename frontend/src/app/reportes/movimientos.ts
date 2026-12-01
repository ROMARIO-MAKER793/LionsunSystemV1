import { Component, OnDestroy, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icono } from '../shared/icono';
import { Subscription, finalize } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { penExacto } from '../guias/operacion-guia.model';
import { ReportesNav } from './reportes-nav';
import { HistorialAjustes, MovimientosService, tiposAjuste } from './movimientos.service';

@Component({selector:'app-movimientos',imports:[FormsModule,RouterLink,DatePipe,ReportesNav,Icono],templateUrl:'./movimientos.html',styleUrl:'./deudas.css'})
export class MovimientosReporte implements OnDestroy {
  readonly api=inject(MovimientosService);
  private readonly clientesApi=inject(ClientesService);
  private readonly auth=inject(AutenticacionService);
  readonly cliente=signal<Cliente|null>(null);
  readonly clientes=signal<Cliente[]>([]);
  readonly historial=signal<HistorialAjustes|null>(null);
  readonly guia=signal<{id:number;numero:string}|null>(null);
  readonly error=signal('');readonly errorBusqueda=signal('');readonly cargando=signal(false);readonly buscando=signal(false);readonly filtrando=signal(false);
  readonly busquedaRealizada=signal(false);readonly masClientes=signal(false);
  readonly pen=penExacto;readonly tipos=tiposAjuste;
  nombre='';numero='';pageClientes=0;
  private nombreConsultado='';private lectura?:Subscription;private busqueda?:Subscription;private filtro?:Subscription;
  private cierre=this.auth.alCerrar.subscribe(()=>this.limpiar());
  buscar(page=0){
    if(!this.api.permitido())return;this.busqueda?.unsubscribe();this.clientes.set([]);this.errorBusqueda.set('');this.masClientes.set(false);
    if(!this.nombre.trim()){this.errorBusqueda.set('Escribe un nombre de cliente.');return;}
    if(page===0)this.nombreConsultado=this.nombre.trim();this.pageClientes=page;this.buscando.set(true);this.busquedaRealizada.set(true);
    this.busqueda=this.clientesApi.listar({nombre:this.nombreConsultado,dni:'',page,size:20}).pipe(finalize(()=>this.buscando.set(false))).subscribe({next:c=>{this.clientes.set(c);this.masClientes.set(c.length===20);},error:e=>this.errorBusqueda.set(this.mensaje(e))});
  }
  editarNombre(){this.busqueda?.unsubscribe();this.clientes.set([]);this.busquedaRealizada.set(false);this.errorBusqueda.set('');this.masClientes.set(false);}
  seleccionar(c:Cliente){this.busqueda?.unsubscribe();this.filtro?.unsubscribe();this.cliente.set(c);this.guia.set(null);this.numero='';this.clientes.set([]);this.busquedaRealizada.set(false);this.errorBusqueda.set('');this.actualizar(0);}
  actualizar(page=0){
    const c=this.cliente();if(!c||!this.api.permitido())return;
    this.lectura?.unsubscribe();this.historial.set(null);this.error.set('');this.cargando.set(true);
    this.lectura=this.api.listar(c.id,this.guia()?.id??null,page).pipe(finalize(()=>this.cargando.set(false))).subscribe({next:h=>this.historial.set(h),error:e=>this.error.set(this.mensaje(e))});
  }
  editarNumero(){this.filtro?.unsubscribe();}
  filtrarGuia(){
    const c=this.cliente();if(!c||!this.api.permitido())return;this.filtro?.unsubscribe();this.error.set('');
    if(!/^\d{6}$/.test(this.numero)){this.error.set('Indica los seis dígitos de la guía, incluidos sus ceros iniciales.');return;}
    this.lectura?.unsubscribe();this.historial.set(null);this.filtrando.set(true);
    this.filtro=this.api.buscarGuia(this.numero,c.id).pipe(finalize(()=>this.filtrando.set(false))).subscribe({next:g=>{this.guia.set(g);this.actualizar();},error:e=>this.error.set(e instanceof Error&&e.message==='OTRO_CLIENTE'?'La guía no pertenece al cliente seleccionado.':this.mensaje(e))});
  }
  quitarGuia(){this.filtro?.unsubscribe();this.guia.set(null);this.numero='';this.actualizar();}
  limpiar(){this.lectura?.unsubscribe();this.busqueda?.unsubscribe();this.filtro?.unsubscribe();this.cliente.set(null);this.clientes.set([]);this.historial.set(null);this.guia.set(null);this.error.set('');this.errorBusqueda.set('');this.nombre='';this.numero='';this.nombreConsultado='';this.pageClientes=0;this.busquedaRealizada.set(false);this.masClientes.set(false);}
  private mensaje(e:unknown){const s=e instanceof HttpErrorResponse?e.status:-1;return s===401?'Tu sesión expiró. Inicia sesión nuevamente.':s===403?'No tienes permiso para esta consulta.':s===404?'No se encontró el cliente o la guía.':s===400?'El servidor rechazó los filtros. Revísalos.':s===0?'No se pudo conectar. Pulsa Actualizar para consultar nuevamente.':s>=500?'El historial no está disponible. Puedes consultar nuevamente con Actualizar.':'No se pudo interpretar el historial.';}
  ngOnDestroy(){this.limpiar();this.cierre.unsubscribe();}
}
