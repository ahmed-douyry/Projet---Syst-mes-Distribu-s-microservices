import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthSession, BankRole } from '../services/auth-session';

export const roleGuard = (role: BankRole): CanActivateFn => () => {
  const auth = inject(AuthSession);
  const router = inject(Router);
  if (!auth.enabled || auth.hasRole(role) || (role === 'CONSEILLER' && auth.isAdmin())) return true;
  if (!auth.authenticated()) {
    void auth.login();
    return false;
  }
  return router.createUrlTree(['/access-denied']);
};
