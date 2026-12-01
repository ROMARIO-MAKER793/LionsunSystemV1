import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Icono } from '../shared/icono';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription, finalize } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Cliente, ClientesService } from '../clientes/clientes.service';
import { fechaLima } from '../inicio/periodo';
import { importeCanonico } from '../guias/registro-guia.model';
import { penExacto } from '../guias/operacion-guia.model';
import { RegistroCobranzaService } from './registro-cobranza.service';
import { GuiaParaCobro } from './registro-cobranza.model';
import { AplicacionCreditoService, ComandoCredito, ReciboCredito } from './aplicacion-credito.service';

@Component({selector:'app-aplicacion-credito',imports:[ReactiveFormsModule,RouterLink,Icono],templateUrl:'./aplicacion-credito.html',styleUrls:['./registro-cobranza.css','./operacion-cobranza.css','./aplicacion-credito.css']})
export class AplicacionDeCredito {
  readonly api=inject(AplicacionCreditoService);
  private readonly lecturas=inject(RegistroCobranzaService);
  private readonly clientesApi=inject(ClientesService);
  private readonly auth=inject(AutenticacionService);
  private readonly router=inject(Router);
  private peticiones=new Subscription(); private busquedaPeticion?:Subscription; private guiasPeticion?:Subscription;
  private guiaActualPeticion?:Subscription;
  private intento:{datos:Readonly<ComandoCredito>;clave:string;clienteId:number}|null=null;
  readonly pen=penExacto; readonly nombre=new FormControl('',{nonNullable:true});
  readonly cliente=signal<Cliente|null>(null); readonly clientes=signal<Cliente[]>([]);
  readonly guias=signal<GuiaParaCobro[]>([]); readonly guia=signal<GuiaParaCobro|null>(null);
  readonly credito=signal<string|null>(null); readonly saldoActual=signal<string|null>(null);
  readonly page=signal(0); readonly hasNext=signal(false); readonly paginaClientes=signal(0);
  readonly cargando=signal(false); readonly buscando=signal(false); readonly guardando=signal(false); readonly consultando=signal(false);
  readonly bloqueado=signal(false); readonly reintentable=signal(false); readonly error=signal(''); readonly errorLectura=signal(''); readonly aviso=signal('');
  readonly recibo=signal<ReciboCredito|null>(null);
  readonly form=new FormGroup({monto:new FormControl('',{nonNullable:true,validators:[c=>importeCanonico(c.value)?null:{monto:true}]}),
    motivo:new FormControl('',{nonNullable:true,validators:[Validators.maxLength(1000),c=>c.value.trim()?null:{motivo:true}]}),confirmar:new FormControl(false,{nonNullable:true,validators:Validators.requiredTrue})});
  constructor(){
    const cierre=this.auth.alCerrar.subscribe(()=>{this.peticiones.unsubscribe();this.clientes.set([]);this.guias.set([]);this.cliente.set(null);this.guia.set(null);this.credito.set(null);this.saldoActual.set(null);this.recibo.set(null);this.intento=null;this.form.reset();this.nombre.reset();this.bloqueado.set(false);this.guardando.set(false);this.reintentable.set(false);});
    inject(DestroyRef).onDestroy(()=>{cierre.unsubscribe();this.peticiones.unsubscribe();this.intento=null;});
  }
  buscar(page=0):void{
    if(!this.api.permitido()||this.bloqueado()||this.buscando()||!this.nombre.value.trim())return;
    this.busquedaPeticion?.unsubscribe();this.buscando.set(true);this.errorLectura.set('');this.paginaClientes.set(page);
    this.busquedaPeticion=this.clientesApi.listar({nombre:this.nombre.value.trim(),dni:'',page,size:20}).pipe(finalize(()=>this.buscando.set(false))).subscribe({next:c=>this.clientes.set(c),error:()=>this.errorLectura.set('No se pudieron buscar clientes. Reintenta.')});this.peticiones.add(this.busquedaPeticion);
  }
  seleccionar(c:Cliente):void{if(this.bloqueado()||!this.api.permitido())return;this.peticiones.unsubscribe();this.peticiones=new Subscription();this.cliente.set(c);this.guia.set(null);this.guias.set([]);this.credito.set(null);this.saldoActual.set(null);this.page.set(0);this.form.controls.confirmar.setValue(false);this.consultar();}
  cargarGuias():void{
    const c=this.cliente();if(!c)return;this.guiasPeticion?.unsubscribe();this.cargando.set(true);
    this.guiasPeticion=this.lecturas.guias(c.id,this.page()).pipe(finalize(()=>this.cargando.set(false))).subscribe({next:p=>{this.guias.set(p.content);this.hasNext.set(p.hasNext);},error:()=>this.errorLectura.set('No se pudieron consultar guías. Reintenta la consulta.')});this.peticiones.add(this.guiasPeticion);
  }
  paginar(delta:number):void{if(this.bloqueado()||this.cargando()||this.page()+delta<0||(delta>0&&!this.hasNext()))return;this.page.update(p=>p+delta);this.guia.set(null);this.cargarGuias();}
  valida(g:GuiaParaCobro):boolean{return g.clienteId===this.cliente()?.id&&g.estado==='VIGENTE'&&g.saldoPendiente!=='0.00'&&g.fechaEntrega<=fechaLima();}
  elegir(id:number):void{if(this.bloqueado())return;const g=this.guias().find(g=>g.id===id);if(g&&this.valida(g)){this.guia.set(g);this.form.controls.confirmar.setValue(false);this.error.set('');}}
  consultar():void{
    const c=this.cliente();if(!c||!this.api.permitido()||this.guardando()||this.consultando())return;
    this.errorLectura.set('');this.credito.set(null);this.saldoActual.set(null);this.consultando.set(true);
    this.peticiones.add(this.lecturas.credito(c.id).pipe(finalize(()=>this.consultando.set(false))).subscribe({next:v=>this.credito.set(v),error:()=>this.errorLectura.set('No se pudo consultar crédito. Reintenta.')}));this.cargarGuias();
    const id=this.intento?.datos.guiaId??this.guia()?.id;
    this.guiaActualPeticion?.unsubscribe();
    if(id){this.guiaActualPeticion=this.api.guia(id).subscribe({next:g=>{if((this.intento?.datos.guiaId??this.guia()?.id)!==id)return;if(g.clienteId===c.id)this.saldoActual.set(g.saldoPendiente);else this.errorLectura.set('La guía ya no pertenece al cliente.');},error:()=>this.errorLectura.set('No se pudo consultar la guía actual.')});this.peticiones.add(this.guiaActualPeticion);}
    if(this.bloqueado()&&!this.recibo())this.aviso.set('La consulta no confirma ni descarta el intento pendiente. No se reenvió la operación.');
  }
  guardar(replay=false):void{
    if(!this.api.permitido()||this.guardando()||this.consultando()||this.cargando()||this.recibo()||(replay?!this.intento||!this.reintentable():this.bloqueado()))return;
    if(!replay){
      if(!this.guia()){this.error.set('Selecciona la guía que recibirá el crédito.');return;}
      this.form.markAllAsTouched();const g=this.guia()!,c=this.cliente();
      if(!c||!this.valida(g)){this.error.set('Selecciona una guía vigente del mismo cliente con deuda.');return;}
      if(this.credito()===null||this.credito()==='0.00'){this.error.set('El cliente no tiene crédito disponible confirmado. Consulta nuevamente.');return;}
      if(this.form.invalid){this.error.set('Revisa el importe positivo con hasta dos decimales, el motivo y la confirmación.');return;}
      this.intento={clienteId:c.id,clave:crypto.randomUUID(),datos:Object.freeze({guiaId:g.id,monto:importeCanonico(this.form.controls.monto.value)!,motivo:this.form.controls.motivo.value.trim()})};
    }
    const i=this.intento!;this.bloqueado.set(true);this.guardando.set(true);this.reintentable.set(false);this.error.set('');
    this.peticiones.add(this.api.aplicar(i.clienteId,i.datos,i.clave).pipe(finalize(()=>this.guardando.set(false))).subscribe({next:r=>{this.recibo.set(r);this.guardando.set(false);this.consultar();},error:(e:unknown)=>{
      if(!this.auth.estaAutenticado())return;const s=e instanceof HttpErrorResponse?e.status:-1;
      if(s===401){this.auth.limpiar();void this.router.navigateByUrl('/login');return;}
      this.error.set(s===409?'Conflicto de crédito, deuda, estado o idempotencia. Conservamos el intento; consulta sin reenviar.':s===403?'Permiso o CSRF rechazado. No se reintentó automáticamente.':s===400?'Datos rechazados: revisa importe, guía y motivo.':s===404?'Cliente o guía no disponible.':'Resultado incierto: la aplicación podría haberse guardado. Conservamos cuerpo y clave.');
      if(s===400||s===404){this.intento=null;this.bloqueado.set(false);this.form.controls.confirmar.setValue(false);}
      this.reintentable.set(s===0||s===-1||s>=500||s===409||s===403);
    }}));
  }
  cancelar():void{if(!this.guardando())void this.router.navigateByUrl('/app/cobranzas');}
  puedeSalir():boolean{if(!this.auth.estaAutenticado()||this.recibo())return true;if(this.guardando())return false;return (!this.intento&&!this.cliente()&&!this.form.dirty)||window.confirm(this.intento?'Salir pierde la clave local del intento; no revierte una aplicación procesada. ¿Salir?':'¿Descartar el borrador y salir?');}
  @HostListener('window:beforeunload',['$event']) antes(e:BeforeUnloadEvent):void{if(this.auth.estaAutenticado()&&!this.recibo()&&(this.intento||this.cliente()||this.form.dirty)){e.preventDefault();e.returnValue='';}}
}
