import { HttpInterceptorFn } from '@angular/common/http';
import { escrituraConCsrf } from '../shared/csrf-escritura';

export const guiasCsrfInterceptor: HttpInterceptorFn = (request, next) =>
  request.method === 'POST' && request.url === '/api/guias' ? escrituraConCsrf(request, next) : next(request);
