import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { defer, map, throwError } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { rangoValido } from '../inicio/periodo';
import { ConsultaIngresos, leerIngresos } from './ingresos.model';

@Injectable({ providedIn: 'root' })
export class IngresosService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AutenticacionService);
  permitido(): boolean { return ['ADMINISTRADOR', 'LECTOR'].includes(this.auth.usuario()?.rol ?? ''); }
  consultar(consulta: ConsultaIngresos) {
    const c = { ...consulta };
    return defer(() => {
      if (!this.auth.estaAutenticado()) return throwError(() => new HttpErrorResponse({ status: 401 }));
      if (!this.permitido()) return throwError(() => new HttpErrorResponse({ status: 403 }));
      if (!rangoValido(c)) return throwError(() => new HttpErrorResponse({ status: 400 }));
      let params = new HttpParams().set('desde', c.desde).set('hasta', c.hasta).set('page', c.page).set('size', 20);
      if (c.clienteId !== null) params = params.set('clienteId', c.clienteId);
      if (c.metodoPago !== null) params = params.set('metodoPago', c.metodoPago);
      if (c.cobradorId !== null) params = params.set('cobradorId', c.cobradorId);
      const agrupado = c.vista !== 'MOVIMIENTOS';
      if (agrupado) params = params.set('agruparPor', c.vista);
      return this.http.get('/api/admin/reportes/cobranzas' + (agrupado ? '/agrupaciones' : ''), { params, responseType: 'text' })
        .pipe(map(raw => leerIngresos(raw, c)));
    });
  }
}
