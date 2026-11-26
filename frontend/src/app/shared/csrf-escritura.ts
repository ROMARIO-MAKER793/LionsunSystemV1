import { inject } from '@angular/core';
import { HttpClient, HttpHandlerFn, HttpRequest } from '@angular/common/http';
import { switchMap } from 'rxjs';
import type { TokenCsrf } from '../auth/autenticacion.service';

// Se invoca dentro de un interceptor, después del interceptor de sesión.
export function escrituraConCsrf(request: HttpRequest<unknown>, next: HttpHandlerFn) {
  return inject(HttpClient).get<TokenCsrf>('/api/auth/csrf').pipe(switchMap(token => {
    if (token?.headerName !== 'X-XSRF-TOKEN' || token.parameterName !== '_csrf' || typeof token.token !== 'string' || !token.token) {
      throw new Error('No se pudo renovar la protección CSRF');
    }
    return next(request.clone({ setHeaders: { 'X-XSRF-TOKEN': token.token } }));
  }));
}
