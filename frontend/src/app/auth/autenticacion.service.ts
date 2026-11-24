import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Subject, catchError, finalize, switchMap, takeUntil, tap, throwError } from 'rxjs';

export type Rol = 'ADMINISTRADOR' | 'VENDEDOR' | 'LECTOR';
export interface Usuario { id: number; nombre: string; username: string; rol: Rol; activo: boolean }
export interface TokenCsrf { headerName: string; parameterName: string; token: string }

@Injectable({ providedIn: 'root' })
export class AutenticacionService {
  private readonly http = inject(HttpClient);
  private readonly identidad = signal<Usuario | null>(null);
  readonly usuario = this.identidad.asReadonly();
  private autorizacion: string | null = null;
  private csrf: TokenCsrf | null = null;
  private readonly cierre = new Subject<void>();
  readonly alCerrar = this.cierre.asObservable();

  estaAutenticado(): boolean { return this.usuario() !== null && this.csrf !== null && this.autorizacion !== null; }
  cabeceras(): Record<string, string> {
    const headers: Record<string, string> = {};
    if (this.autorizacion) headers['Authorization'] = this.autorizacion;
    return headers;
  }
  cabecerasCsrf(): Record<string, string> {
    return this.csrf ? { [this.csrf.headerName]: this.csrf.token } : {};
  }
  ingresar(username: string, password: string) {
    this.limpiar();
    if (!username.trim() || username.includes(':') || !password) {
      return throwError(() => new Error('Datos de acceso inválidos'));
    }
    const bytes = new TextEncoder().encode(`${username.trim()}:${password}`);
    this.autorizacion = `Basic ${btoa(Array.from(bytes, b => String.fromCharCode(b)).join(''))}`;
    let actual: Usuario;
    return this.http.get<Usuario>('/api/auth/me').pipe(
      tap(usuario => {
        if (!usuario || usuario.activo !== true || !Number.isInteger(usuario.id) ||
            typeof usuario.nombre !== 'string' || typeof usuario.username !== 'string' ||
            !['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'].includes(usuario.rol)) {
          throw new HttpErrorResponse({ status: 401 });
        }
        actual = usuario;
      }),
      switchMap(() => this.http.get<TokenCsrf>('/api/auth/csrf')),
      tap(token => {
        // El contrato existente usa un token JSON enmascarado, no el valor de la cookie.
        if (token?.headerName !== 'X-XSRF-TOKEN' || token.parameterName !== '_csrf' ||
            typeof token.token !== 'string' || !token.token) throw new Error('Contrato CSRF inválido');
        this.csrf = { ...token };
        this.identidad.set({ ...actual });
      }),
      takeUntil(this.alCerrar),
      catchError((error: unknown) => { this.limpiar(); return throwError(() => error); }),
      finalize(() => { if (!this.estaAutenticado()) this.limpiar(); }),
    );
  }
  limpiar(): void {
    this.autorizacion = null;
    this.csrf = null;
    this.identidad.set(null);
    this.cierre.next(); // Cancela solicitudes para impedir respuestas tardías tras salir.
  }
}
