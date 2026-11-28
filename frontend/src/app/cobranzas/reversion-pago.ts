import { Component, DestroyRef, HostListener, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormControl,FormGroup,ReactiveFormsModule,Validators } from '@angular/forms';
import { ActivatedRoute,Router,RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription,finalize } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { RegistroCobranzaService } from './registro-cobranza.service';
import { GuiaParaCobro } from './registro-cobranza.model';
import { PagoReversible,ReciboReversion,ReversionPagoService } from './reversion-pago.service';
import { penExacto } from '../guias/operacion-guia.model';

@Component({selector:'app-reversion-pago',imports:[ReactiveFormsModule,RouterLink,DatePipe],templateUrl:'./reversion-pago.html',styleUrl:'./registro-cobranza.css'})
export class ReversionDePago {
  readonly api=inject(ReversionPagoService);private readonly lectura=inject(RegistroCobranzaService);
  private readonly auth=inject(AutenticacionService);private readonly router=inject(Router);
  private readonly ruta=inject(ActivatedRoute);private peticiones=new Subscription();
  private consulta?:Subscription;
  private relacionadas=new Subscription();
  private intento:{base:Readonly<PagoReversible>;motivo:string;clave:string}|null=null;
  readonly pen=penExacto;readonly base=signal<PagoReversible|null>(null);readonly actual=signal<PagoReversible|null>(null);
  readonly credito=signal<string|null>(null);readonly guias=signal<GuiaParaCobro[]>([]);readonly recibo=signal<ReciboReversion|null>(null);
  readonly cargando=signal(false);readonly guardando=signal(false);readonly bloqueado=signal(false);readonly reintentable=signal(false);
  readonly error=signal('');readonly errorConsulta=signal('');readonly aviso=signal('');
  readonly form=new FormGroup({motivo:new FormControl('',{nonNullable:true,validators:[Validators.maxLength(1000),c=>c.value.trim()?null:{motivo:true}]}),confirmar:new FormControl(false,{nonNullable:true,validators:Validators.requiredTrue})});
  id=0;
  constructor(){
    const cierre=this.auth.alCerrar.subscribe(()=>{this.peticiones.unsubscribe();this.base.set(null);this.actual.set(null);this.credito.set(null);this.guias.set([]);this.recibo.set(null);this.form.reset();this.intento=null;this.guardando.set(false);this.bloqueado.set(false);this.reintentable.set(false);});
    const navegacion=this.ruta.paramMap.subscribe(p=>{
      this.peticiones.unsubscribe();this.peticiones=new Subscription();this.intento=null;this.base.set(null);this.actual.set(null);this.recibo.set(null);this.credito.set(null);this.guias.set([]);this.bloqueado.set(false);this.reintentable.set(false);this.cargando.set(false);this.guardando.set(false);this.error.set('');this.aviso.set('');this.form.reset();
      const id=p.get('id');this.id=id&&/^[1-9]\d*$/.test(id)?Number(id):0;
      if(!Number.isInteger(this.id)||this.id<=0||this.id>2147483647)this.error.set('Identificador de cobranza inválido.');else this.consultar();
    });
    inject(DestroyRef).onDestroy(()=>{cierre.unsubscribe();navegacion.unsubscribe();this.peticiones.unsubscribe();this.intento=null;});
  }
  consultar():void{
    if(!this.api.permitido()||this.guardando()||this.cargando()||!Number.isInteger(this.id)||this.id<=0||this.id>2147483647)return;
    this.consulta?.unsubscribe();this.actual.set(null);this.credito.set(null);this.guias.set([]);this.cargando.set(true);this.errorConsulta.set('');
    this.relacionadas.unsubscribe();this.relacionadas=new Subscription();this.peticiones.add(this.relacionadas);
    this.consulta=this.api.obtener(this.id).pipe(finalize(()=>this.cargando.set(false))).subscribe({next:p=>{
      this.actual.set(p);if(!this.base())this.base.set(p);
      const b=this.intento?.base??this.base()!;
      if(p.pagoId!==b.pagoId||p.clienteId!==b.clienteId){this.errorConsulta.set('La identidad del pago cambió. No se adoptó la respuesta.');this.actual.set(null);return;}
      this.relacionadas.add(this.lectura.credito(b.clienteId).subscribe({next:c=>this.credito.set(c),error:()=>this.errorConsulta.set('No se pudo consultar el crédito actual.')}));
      this.relacionadas.add(this.lectura.guias(b.clienteId,0).subscribe({next:p=>this.guias.set(p.content),error:()=>this.errorConsulta.set('No se pudo consultar la primera página de guías.')}));
    },error:()=>this.errorConsulta.set('No se pudo consultar el pago. Reintenta; no se enviaron reversiones.')});this.peticiones.add(this.consulta);
    if(this.intento&&!this.recibo())this.aviso.set('Esta consulta no confirma ni descarta el intento. No se reenvió la reversión.');
  }
  guardar(replay=false):void{
    if(!this.api.permitido()||this.guardando()||this.cargando()||this.recibo()||(replay?!this.intento||!this.reintentable():this.bloqueado()))return;
    if(!replay){
      const b=this.actual()??this.base();this.form.markAllAsTouched();
      if(!b||b.estado!=='VIGENTE'){this.error.set('El pago debe estar vigente. Consulta su estado actual.');return;}
      if(this.form.invalid){this.error.set('Escribe un motivo de hasta 1000 caracteres y confirma la reversión completa del pago.');return;}
      this.intento={base:Object.freeze({...b}),motivo:this.form.controls.motivo.value.trim(),clave:crypto.randomUUID()};
    }
    const i=this.intento!;this.guardando.set(true);this.bloqueado.set(true);this.reintentable.set(false);this.error.set('');
    this.peticiones.add(this.api.revertir(i.base,i.motivo,i.clave).pipe(finalize(()=>this.guardando.set(false))).subscribe({next:r=>{this.recibo.set(r);this.guardando.set(false);this.consultar();},error:(e:unknown)=>{
      if(!this.auth.estaAutenticado())return;const s=e instanceof HttpErrorResponse?e.status:-1;
      if(s===401){this.auth.limpiar();void this.router.navigateByUrl('/login');return;}
      this.error.set(s===400?'Motivo rechazado. Revisa los datos y confirma nuevamente.':s===403?'Permiso o CSRF rechazado. La reversión requiere ADMINISTRADOR.':s===404?'El pago no está disponible.':s===409?'Conflicto de estado, reversión previa, idempotencia u otra regla. Conservamos el intento: consulta antes de decidir.':'No se pudo confirmar el resultado. El pago podría haberse revertido. Conservamos cuerpo y clave.');
      if(s===400||s===404){this.intento=null;this.bloqueado.set(false);this.form.controls.confirmar.setValue(false);}
      this.reintentable.set(s===0||s===-1||s>=500||s===403||s===409);
    }}));
  }
  cancelar():void{if(!this.guardando())void this.router.navigateByUrl('/app/cobranzas');}
  private borrador():boolean{return this.form.dirty||!!this.form.controls.motivo.value||this.form.controls.confirmar.value;}
  puedeSalir():boolean{if(!this.auth.estaAutenticado()||this.recibo())return true;if(this.guardando())return false;return (!this.intento&&!this.borrador())||window.confirm(this.intento?'Salir pierde la clave local y no deshace una reversión procesada. ¿Salir?':'¿Descartar el motivo y salir?');}
  @HostListener('window:beforeunload',['$event']) antes(e:BeforeUnloadEvent):void{if(this.auth.estaAutenticado()&&!this.recibo()&&(this.intento||this.borrador())){e.preventDefault();e.returnValue='';}}
}
