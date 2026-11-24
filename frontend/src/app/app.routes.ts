import { Routes } from '@angular/router';
import { autenticacionGuard } from './auth/autenticacion.guard';
import { Login } from './login/login';
import { Bienvenida } from './bienvenida/bienvenida';

export const routes: Routes = [
  { path: 'login', component: Login, title: 'Iniciar sesión · Lionsun' },
  { path: 'app', component: Bienvenida, canActivate: [autenticacionGuard], title: 'Bienvenido · Lionsun' },
  { path: '', pathMatch: 'full', redirectTo: 'app' },
  { path: '**', redirectTo: 'app' },
];
