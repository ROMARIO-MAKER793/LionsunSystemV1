import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Marca } from '../shared/marca';

@Component({
  selector: 'app-bienvenida', imports: [Marca],
  template: `<header><div class="identidad"><app-marca /><strong>Lionsun</strong></div><button class="salir" (click)="salir()">Cerrar sesión</button></header>
    <main>@if (auth.usuario(); as usuario) {<p class="subtitulo">ACCESO AL SISTEMA</p><h1>Bienvenido</h1><p class="nombre">{{ usuario.nombre }}</p><p>Rol: <strong>{{ usuario.rol }}</strong></p>}</main>`,
  styles: `header{background:#0d1f46;color:white;display:flex;align-items:center;justify-content:space-between;gap:1rem;padding:1rem clamp(1rem,5vw,4rem)}.identidad{display:flex;align-items:center;gap:.8rem}.identidad app-marca{width:2.8rem;height:2.8rem}.identidad strong{font-size:1.5rem}.salir{background:transparent;border:1px solid #b4cdff;color:white;padding:.8rem 1rem;border-radius:.6rem;cursor:pointer;min-height:3rem}.salir:focus-visible{outline-color:white}main{max-width:50rem;margin:clamp(2rem,10vw,7rem) auto;padding:0 1.5rem}.subtitulo{color:#123d85;font-size:.8rem;font-weight:700;letter-spacing:.12em}h1{font-size:clamp(2rem,6vw,3rem);margin:1rem 0}.nombre{font-size:1.5rem}`,
})
export class Bienvenida {
  readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  salir(): void { this.auth.limpiar(); void this.router.navigateByUrl('/login', { replaceUrl: true }); }
}
