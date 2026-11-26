import { Routes } from '@angular/router';
import { autenticacionGuard } from './auth/autenticacion.guard';
import { Login } from './login/login';
import { Layout } from './layout/layout';
import { Inicio } from './inicio/inicio';

export const routes: Routes = [
  { path: 'login', component: Login, title: 'Iniciar sesión · Lionsun' },
  { path: 'app', component: Layout, canActivate: [autenticacionGuard], children: [
    { path: '', component: Inicio, title: 'Inicio · Lionsun' },
  ] },
  { path: '', pathMatch: 'full', redirectTo: 'app' },
  { path: '**', redirectTo: 'app' },
];
