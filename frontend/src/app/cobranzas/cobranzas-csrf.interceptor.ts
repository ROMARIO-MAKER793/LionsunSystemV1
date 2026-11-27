import { HttpInterceptorFn } from '@angular/common/http';
import { escrituraConCsrf } from '../shared/csrf-escritura';

export const cobranzasCsrfInterceptor: HttpInterceptorFn = (request, next) =>
  request.method === 'POST' && request.url === '/api/cobranzas' ? escrituraConCsrf(request, next) : next(request);
