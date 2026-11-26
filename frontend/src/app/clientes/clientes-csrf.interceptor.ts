import { HttpInterceptorFn } from '@angular/common/http';
import { escrituraConCsrf } from '../shared/csrf-escritura';

// Después del interceptor de sesión: sustituye su token en memoria por un par recién obtenido.
// Solo escrituras administrativas de Clientes; no intercepta login, logout ni operaciones financieras.
export const clientesCsrfInterceptor: HttpInterceptorFn = (request, next) => {
  const escrituraCliente = (request.method === 'POST' && request.url === '/api/clientes') ||
    (request.method === 'PUT' && /^\/api\/clientes\/[1-9]\d*$/.test(request.url)) ||
    (request.method === 'PATCH' && /^\/api\/clientes\/[1-9]\d*\/estado$/.test(request.url));
  if (!escrituraCliente) return next(request);
  return escrituraConCsrf(request, next);
};
