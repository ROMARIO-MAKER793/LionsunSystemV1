import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Observable, Subject, catchError, defer, finalize, map, of, shareReplay, switchMap, takeUntil, tap, throwError } from 'rxjs';

export type Rol = 'ADMINISTRADOR' | 'VENDEDOR' | 'LECTOR';
export interface Usuario { id: number; nombre: string; username: string; rol: Rol; activo: boolean }
export interface TokenCsrf { headerName: string; parameterName: string; token: string }

@Injectable({ providedIn: 'root' })
export class AutenticacionService {
  private readonly http = inject(HttpClient);
  private readonly identidad = signal<Usuario | null>(null);
  readonly usuario = this.identidad.asReadonly();
  private csrf: TokenCsrf | null = null;
  private comprobada = false;
  private restauracion?: Observable<boolean>;
  private readonly cierre = new Subject<void>();
  readonly alCerrar = this.cierre.asObservable();
  private readonly canal = typeof window !== 'undefined' && window.BroadcastChannel
    ? new window.BroadcastChannel('lionsun-sesion') : null;

  constructor() {
    // No se transmiten identidades ni secretos. Otra pestaña debe descartar su contexto anterior.
    if (this.canal) this.canal.onmessage = evento => { if (evento.data === 'sesion-cambiada') this.limpiar(); };
    inject(DestroyRef).onDestroy(() => this.canal?.close());
  }

  estaAutenticado(): boolean { return this.usuario() !== null && this.csrf !== null; }
  cabecerasCsrf(): Record<string, string> {
    return this.csrf ? { [this.csrf.headerName]: this.csrf.token } : {};
  }
  private obtenerCsrf() {
    return this.http.get<TokenCsrf>('/api/auth/csrf').pipe(tap(token => {
      if (token?.headerName !== 'X-XSRF-TOKEN' || token.parameterName !== '_csrf' ||
          typeof token.token !== 'string' || !token.token) throw new Error('Contrato CSRF inválido');
      this.csrf = { ...token };
    }));
  }
  private obtenerIdentidad() {
    return this.http.get<Usuario>('/api/auth/me').pipe(
      tap(usuario => {
        if (!usuario || usuario.activo !== true || !Number.isInteger(usuario.id) || usuario.id <= 0 ||
            typeof usuario.nombre !== 'string' || typeof usuario.username !== 'string' ||
            !['ADMINISTRADOR', 'VENDEDOR', 'LECTOR'].includes(usuario.rol)) {
          throw new HttpErrorResponse({ status: 401 });
        }
      }),
    );
  }

  ingresar(username: string, password: string) {
    return defer(() => {
      this.limpiar();
      if (!username.trim() || username.includes(':') || !password) return throwError(() => new Error('Datos de acceso inválidos'));
      const cuerpo = new HttpParams().set('username', username.trim()).set('password', password);
      return this.obtenerCsrf().pipe(
        switchMap(() => this.http.post<void>('/api/auth/login', cuerpo)),
        tap(() => this.canal?.postMessage('sesion-cambiada')),
        // Login elimina el token anterior; publicar identidad solo después de renovar CSRF.
        switchMap(() => this.obtenerCsrf()),
        switchMap(() => this.obtenerIdentidad()),
        tap(usuario => this.identidad.set({ ...usuario })),
        takeUntil(this.alCerrar),
        catchError((error: unknown) => { this.limpiar(); return throwError(() => error); }),
        finalize(() => { if (!this.estaAutenticado()) this.csrf = null; }),
      );
    });
  }

  restaurar(): Observable<boolean> {
    if (this.estaAutenticado()) return of(true);
    if (this.comprobada) return of(false);
    if (!this.restauracion) {
      this.restauracion = this.obtenerIdentidad().pipe(
        switchMap(usuario => this.obtenerCsrf().pipe(map(() => usuario))),
        tap(usuario => { this.identidad.set({ ...usuario }); this.comprobada = true; }),
        map(() => true),
        takeUntil(this.alCerrar),
        catchError((error: unknown) => {
          this.identidad.set(null); this.csrf = null;
          this.comprobada = error instanceof HttpErrorResponse && error.status === 401;
          return of(false);
        }),
        finalize(() => { this.restauracion = undefined; }),
        shareReplay({ bufferSize: 1, refCount: true }),
      );
    }
    return this.restauracion;
  }

  cerrarSesion() {
    return defer(() => {
      this.limpiar(); // Borra datos financieros y cancela solicitudes incluso si falla la red.
      this.canal?.postMessage('sesion-cambiada');
      return this.obtenerCsrf().pipe(
        switchMap(() => this.http.post<void>('/api/auth/logout', null)),
        finalize(() => { this.csrf = null; }),
      );
    });
  }
  limpiar(): void {
    this.csrf = null;
    this.identidad.set(null);
    this.comprobada = true;
    this.restauracion = undefined;
    this.cierre.next(); // Cancela solicitudes para impedir respuestas tardías tras salir.
  }
}
