import { Routes } from '@angular/router';
import { autenticacionGuard } from './auth/autenticacion.guard';
import { Login } from './login/login';
import { Layout } from './layout/layout';
import { Inicio } from './inicio/inicio';
import { Clientes } from './clientes/clientes';
import { FichaCliente } from './clientes/ficha-cliente';
import { ClienteFormulario, clienteFormularioGuard } from './clientes/cliente-formulario';
import { Guias } from './guias/guias';
import { DetalleGuia } from './guias/guia-detalle';
import { RegistroDeGuia, registroGuiaGuard } from './guias/guia-registro';

export const routes: Routes = [
  { path: 'login', component: Login, title: 'Iniciar sesión · Lionsun' },
  { path: 'app', component: Layout, canActivate: [autenticacionGuard], children: [
    { path: '', component: Inicio, title: 'Inicio · Lionsun' },
    { path: 'clientes', component: Clientes, canActivate: [autenticacionGuard], title: 'Clientes · Lionsun' },
    { path: 'clientes/nuevo', component: ClienteFormulario, canActivate: [autenticacionGuard], canDeactivate: [clienteFormularioGuard], data: { modo: 'crear' }, title: 'Nuevo cliente · Lionsun' },
    { path: 'clientes/:id/editar', component: ClienteFormulario, canActivate: [autenticacionGuard], canDeactivate: [clienteFormularioGuard], data: { modo: 'editar' }, title: 'Editar cliente · Lionsun' },
    { path: 'clientes/:id/estado', component: ClienteFormulario, canActivate: [autenticacionGuard], canDeactivate: [clienteFormularioGuard], data: { modo: 'estado' }, title: 'Estado del cliente · Lionsun' },
    { path: 'clientes/:id', component: FichaCliente, canActivate: [autenticacionGuard], title: 'Ficha de cliente · Lionsun' },
    { path: 'guias', component: Guias, canActivate: [autenticacionGuard], title: 'Guías · Lionsun' },
    { path: 'guias/nueva', component: RegistroDeGuia, canActivate: [autenticacionGuard], canDeactivate: [registroGuiaGuard], title: 'Nueva guía · Lionsun' },
    { path: 'guias/:id', component: DetalleGuia, canActivate: [autenticacionGuard], title: 'Detalle de guía · Lionsun' },
  ] },
  { path: '', pathMatch: 'full', redirectTo: 'app' },
  { path: '**', redirectTo: 'app' },
];
