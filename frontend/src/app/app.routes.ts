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
import { CorreccionDeGuia, correccionGuiaGuard } from './guias/guia-correccion';
import type { OperacionDeGuia } from './guias/guia-operacion';
import type { RegistroDeCobranza } from './cobranzas/registro-cobranza';
import type { AplicacionDeCredito } from './cobranzas/aplicacion-credito';
import type { ReversionDePago } from './cobranzas/reversion-pago';

export const routes: Routes = [
  { path: 'login', component: Login, title: 'Iniciar sesión · Lionsun' },
  { path: 'app', component: Layout, canActivate: [autenticacionGuard], children: [
    { path: 'reportes/body-secret', loadComponent: () => import('./reportes/body-secret').then(m => m.BodySecret), canActivate: [autenticacionGuard], title: 'Body Secret · Lionsun' },
    { path: 'reportes/movimientos', loadComponent: () => import('./reportes/movimientos').then(m => m.MovimientosReporte), canActivate: [autenticacionGuard], title: 'Movimientos y auditoría · Lionsun' },
    { path: 'reportes/ingresos', loadComponent: () => import('./reportes/ingresos').then(m => m.ReporteDeIngresos), canActivate: [autenticacionGuard], title: 'Ingresos y cobranzas · Lionsun' },
    { path: 'reportes', loadComponent: () => import('./reportes/deudas').then(m => m.ReporteDeudas), canActivate: [autenticacionGuard], title: 'Deudas y antigüedad · Lionsun' },
    { path: '', component: Inicio, title: 'Inicio · Lionsun' },
    { path: 'cobranzas', loadComponent: () => import('./cobranzas/cobranzas').then(m => m.Cobranzas), canActivate: [autenticacionGuard], title: 'Cobranzas · Lionsun' },
    { path: 'cobranzas/:id/revertir', loadComponent: () => import('./cobranzas/reversion-pago').then(m => m.ReversionDePago), canActivate: [autenticacionGuard], canDeactivate: [(c: ReversionDePago) => c.puedeSalir()], title: 'Revertir pago · Lionsun' },
    { path: 'cobranzas/aplicar-credito', loadComponent: () => import('./cobranzas/aplicacion-credito').then(m => m.AplicacionDeCredito), canActivate: [autenticacionGuard], canDeactivate: [(c: AplicacionDeCredito) => c.puedeSalir()], title: 'Aplicar crédito existente · Lionsun' },
    { path: 'cobranzas/nueva', loadComponent: () => import('./cobranzas/registro-cobranza').then(m => m.RegistroDeCobranza), canActivate: [autenticacionGuard], canDeactivate: [(c: RegistroDeCobranza) => c.puedeSalir()], title: 'Nueva cobranza · Lionsun' },
    { path: 'clientes', component: Clientes, canActivate: [autenticacionGuard], title: 'Clientes · Lionsun' },
    { path: 'clientes/nuevo', component: ClienteFormulario, canActivate: [autenticacionGuard], canDeactivate: [clienteFormularioGuard], data: { modo: 'crear' }, title: 'Nuevo cliente · Lionsun' },
    { path: 'clientes/:id/editar', component: ClienteFormulario, canActivate: [autenticacionGuard], canDeactivate: [clienteFormularioGuard], data: { modo: 'editar' }, title: 'Editar cliente · Lionsun' },
    { path: 'clientes/:id/estado', component: ClienteFormulario, canActivate: [autenticacionGuard], canDeactivate: [clienteFormularioGuard], data: { modo: 'estado' }, title: 'Estado del cliente · Lionsun' },
    { path: 'clientes/:id', component: FichaCliente, canActivate: [autenticacionGuard], title: 'Ficha de cliente · Lionsun' },
    { path: 'guias', component: Guias, canActivate: [autenticacionGuard], title: 'Guías · Lionsun' },
    { path: 'guias/nueva', component: RegistroDeGuia, canActivate: [autenticacionGuard], canDeactivate: [registroGuiaGuard], title: 'Nueva guía · Lionsun' },
    { path: 'guias/:id/corregir', component: CorreccionDeGuia, canActivate: [autenticacionGuard], canDeactivate: [correccionGuiaGuard], title: 'Corregir datos · Lionsun' },
    { path: 'guias/:id/importe', loadComponent: () => import('./guias/guia-operacion').then(m => m.OperacionDeGuia), canActivate: [autenticacionGuard], canDeactivate: [(c: OperacionDeGuia) => c.puedeSalir()], data: { operacion: 'importe' }, title: 'Corregir importe · Lionsun' },
    { path: 'guias/:id/anular', loadComponent: () => import('./guias/guia-operacion').then(m => m.OperacionDeGuia), canActivate: [autenticacionGuard], canDeactivate: [(c: OperacionDeGuia) => c.puedeSalir()], data: { operacion: 'anulacion' }, title: 'Anular guía · Lionsun' },
    { path: 'guias/:id', component: DetalleGuia, canActivate: [autenticacionGuard], title: 'Detalle de guía · Lionsun' },
  ] },
  { path: '', pathMatch: 'full', redirectTo: 'app' },
  { path: '**', redirectTo: 'app' },
];
