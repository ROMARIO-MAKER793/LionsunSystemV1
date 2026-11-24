import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { AutenticacionService } from '../auth/autenticacion.service';
import { Marca } from '../shared/marca';

@Component({ selector: 'app-login', imports: [ReactiveFormsModule, Marca], templateUrl: './login.html', styleUrl: './login.css' })
export class Login {
  private readonly auth = inject(AutenticacionService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly visible = signal(false);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly form = new FormGroup({
    usuario: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(/^[^:\s]+$/)] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  ingresar(): void {
    if (this.cargando()) return;
    this.error.set('');
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const { usuario, password } = this.form.getRawValue();
    this.cargando.set(true);
    this.auth.ingresar(usuario, password).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => { this.cargando.set(false); this.form.controls.password.reset(); this.visible.set(false); }),
    ).subscribe({
      next: () => { void this.router.navigateByUrl('/app', { replaceUrl: true }); },
      error: (error: unknown) => {
        const status = error instanceof HttpErrorResponse ? error.status : -1;
        this.error.set(status === 401 ? 'Usuario o contraseña incorrectos.' :
          status === 403 ? 'No se pudo autorizar el acceso. Inténtalo nuevamente.' :
          status === 0 ? 'No se pudo conectar con Lionsun. Revisa la conexión e inténtalo nuevamente.' :
          'No se pudo iniciar sesión. Inténtalo nuevamente en unos momentos.');
      },
    });
  }
}
