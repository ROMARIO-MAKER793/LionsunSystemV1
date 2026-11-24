import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AutenticacionService } from './autenticacion.service';

export const autenticacionGuard: CanActivateFn = () =>
  inject(AutenticacionService).estaAutenticado() || inject(Router).createUrlTree(['/login']);
