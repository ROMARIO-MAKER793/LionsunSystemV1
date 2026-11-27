import { HttpInterceptorFn } from '@angular/common/http';
import { escrituraConCsrf } from '../shared/csrf-escritura';

export const guiasCsrfInterceptor: HttpInterceptorFn = (request, next) =>
  ((request.method === 'POST' && request.url === '/api/guias') ||
    (request.method === 'PATCH' && /^\/api\/guias\/[1-9]\d*(\/importe)?$/.test(request.url)) ||
    (request.method === 'POST' && /^\/api\/admin\/guias\/[1-9]\d*\/anulacion$/.test(request.url))) ? escrituraConCsrf(request, next) : next(request);
