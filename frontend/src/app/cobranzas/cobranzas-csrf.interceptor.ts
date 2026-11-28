import { HttpInterceptorFn } from '@angular/common/http';
import { escrituraConCsrf } from '../shared/csrf-escritura';

export const cobranzasCsrfInterceptor: HttpInterceptorFn = (request, next) =>
  request.method === 'POST' && (request.url === '/api/cobranzas' || /^\/api\/clientes\/[1-9]\d*\/credito\/aplicaciones$/.test(request.url) || /^\/api\/admin\/pagos\/[1-9]\d*\/reversion$/.test(request.url)) ? escrituraConCsrf(request, next) : next(request);
