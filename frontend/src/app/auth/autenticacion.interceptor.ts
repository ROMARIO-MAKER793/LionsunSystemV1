import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { takeUntil } from 'rxjs';
import { AutenticacionService } from './autenticacion.service';

export const autenticacionInterceptor: HttpInterceptorFn = (request, next) => {
  // Solo rutas relativas de nuestra API: nunca añadir secretos a URL externas.
  if (!request.url.startsWith('/api/') || request.url.includes('\\')) return next(request);
  const auth = inject(AutenticacionService);
  const escritura = !['GET', 'HEAD', 'OPTIONS'].includes(request.method);
  return next(request.clone({
    setHeaders: { ...auth.cabeceras(), ...(escritura ? auth.cabecerasCsrf() : {}), 'X-Requested-With': 'XMLHttpRequest' },
    withCredentials: true,
  })).pipe(takeUntil(auth.alCerrar));
};
