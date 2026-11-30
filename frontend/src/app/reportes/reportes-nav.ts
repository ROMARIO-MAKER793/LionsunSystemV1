import { Component, inject } from '@angular/core';
import { AutenticacionService } from '../auth/autenticacion.service';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({ selector: 'app-reportes-nav', imports: [RouterLink, RouterLinkActive],
  template: `<nav aria-label="Reportes"><a routerLink="/app/reportes" routerLinkActive="actual" [routerLinkActiveOptions]="{exact:true}" ariaCurrentWhenActive="page">Deudas y antigüedad</a><a routerLink="/app/reportes/ingresos" routerLinkActive="actual" ariaCurrentWhenActive="page">Ingresos y cobranzas</a><a routerLink="/app/reportes/movimientos" routerLinkActive="actual" ariaCurrentWhenActive="page">Movimientos y auditoría</a>@if (auth.usuario()?.rol === 'ADMINISTRADOR' || auth.usuario()?.rol === 'LECTOR') {<a routerLink="/app/reportes/body-secret" routerLinkActive="actual" ariaCurrentWhenActive="page">Body Secret</a>}</nav>`,
  styles: `nav{display:flex;flex-wrap:wrap;gap:.7rem;margin-bottom:1.5rem}a{color:#1454c4;padding:.65rem;border:1px solid #b7c7df;border-radius:.4rem;text-decoration:none}.actual{background:#eef4ff;font-weight:700;border-color:#1454c4}a:focus-visible{outline:3px solid #1454c4;outline-offset:2px}`,
})
export class ReportesNav { readonly auth = inject(AutenticacionService); }
