import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Consulta, leerDeudas, leerGuias } from './deudas.model';

@Injectable({ providedIn: 'root' })
export class DeudasService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  permitido(): boolean { return ['ADMINISTRADOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? ''); }
  private consultar(ruta: string, params: HttpParams) {
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!this.permitido()) return throwError(() => new HttpErrorResponse({ status: 403 }));
      return this.http.get(ruta, { params, responseType: 'text' });
    });
  }
  deudas(consulta: Consulta) {
    const c = { ...consulta };
    let params = new HttpParams().set('orden', c.orden).set('page', c.page).set('size', 20);
    if (c.clienteId !== null) params = params.set('clienteId', c.clienteId);
    return this.consultar('/api/admin/reportes/deudores', params).pipe(map(raw => leerDeudas(raw, c)));
  }
  guias(clienteId: number, page: number) {
    return this.consultar(`/api/admin/reportes/deudores/${clienteId}/guias`, new HttpParams().set('page', page).set('size', 20))
      .pipe(map(raw => leerGuias(raw, clienteId, page)));
  }
}
