import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AutenticacionService } from './autenticacion.service';

export const autenticacionGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(AutenticacionService).restaurar().pipe(map(valida => valida || router.createUrlTree(['/login'])));
};
