import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/** Control de ingreso: rol STAFF o ADMIN. El backend vuelve a chequearlo en cada llamada. */
export const staffGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.puedeControlar()) {
    return true;
  }

  router.navigate(['/']);
  return false;
};
