import { ApplicationConfig } from '@angular/core';
import { provideHttpClient, withInterceptors, withNoXsrfProtection } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { autenticacionInterceptor } from './auth/autenticacion.interceptor';
import { clientesCsrfInterceptor } from './clientes/clientes-csrf.interceptor';
import { guiasCsrfInterceptor } from './guias/guias-csrf.interceptor';
import { cobranzasCsrfInterceptor } from './cobranzas/cobranzas-csrf.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [provideRouter(routes), provideHttpClient(withNoXsrfProtection(), withInterceptors([autenticacionInterceptor, clientesCsrfInterceptor, guiasCsrfInterceptor, cobranzasCsrfInterceptor]))],
};
