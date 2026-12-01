import { Component, inject } from '@angular/core';
import { AutenticacionService } from '../auth/autenticacion.service';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { Icono } from '../shared/icono';

@Component({ selector: 'app-reportes-nav', imports: [RouterLink, RouterLinkActive, Icono],
  template: `<header class="cabecera-modulo"><h1>Reportes</h1><span class="contexto-comercial">PEN · America/Lima</span></header><nav aria-label="Reportes"><a routerLink="/app/reportes" routerLinkActive="actual" [routerLinkActiveOptions]="{exact:true}" ariaCurrentWhenActive="page"><app-icono nombre="deuda" />Deudas y antigüedad</a><a routerLink="/app/reportes/ingresos" routerLinkActive="actual" ariaCurrentWhenActive="page"><app-icono nombre="cobranzas" />Ingresos y cobranzas</a><a routerLink="/app/reportes/movimientos" routerLinkActive="actual" ariaCurrentWhenActive="page"><app-icono nombre="reportes" />Movimientos y auditoría</a>@if (auth.usuario()?.rol === 'ADMINISTRADOR' || auth.usuario()?.rol === 'LECTOR') {<a routerLink="/app/reportes/body-secret" routerLinkActive="actual" ariaCurrentWhenActive="page"><app-icono nombre="clientes" />Body Secret</a>}</nav>`,
  styleUrl: './reportes-nav.css',
})
export class ReportesNav { readonly auth = inject(AutenticacionService); }
