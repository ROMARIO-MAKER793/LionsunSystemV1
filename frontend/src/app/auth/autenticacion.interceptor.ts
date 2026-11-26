import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { takeUntil } from 'rxjs';
import { catchError, throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { AutenticacionService } from './autenticacion.service';

export const autenticacionInterceptor: HttpInterceptorFn = (request, next) => {
  // Solo rutas relativas de nuestra API: nunca añadir secretos a URL externas.
  if (!request.url.startsWith('/api/') || request.url.includes('\\')) return next(request);
  const auth = inject(AutenticacionService);
  const router = inject(Router);
  const escritura = !['GET', 'HEAD', 'OPTIONS'].includes(request.method);
  return next(request.clone({
    setHeaders: { ...(escritura ? auth.cabecerasCsrf() : {}), 'X-Requested-With': 'XMLHttpRequest' },
    withCredentials: true,
  })).pipe(takeUntil(auth.alCerrar), catchError((error: unknown) => {
    if (error instanceof HttpErrorResponse && error.status === 401 && !request.url.startsWith('/api/auth/')) {
      auth.limpiar();
      void router.navigateByUrl('/login', { replaceUrl: true });
    }
    return throwError(() => error);
  }));
};
