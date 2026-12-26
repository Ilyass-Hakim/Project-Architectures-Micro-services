import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { hasRole } from './keycloak';

export const roleGuard = (role: 'CLIENT' | 'ADVISOR'): CanActivateFn => () =>
  hasRole(role) || inject(Router).createUrlTree(['/']);

export const homeRedirect: CanActivateFn = () => {
  const router = inject(Router);
  if (hasRole('ADVISOR')) return router.createUrlTree(['/advisor/dashboard']);
  if (hasRole('CLIENT')) return router.createUrlTree(['/client']);
  return true;
};
