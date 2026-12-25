import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';
import { AuthSession } from '../services/auth-session';

export const authenticatedGuard: CanActivateFn = () => {
  const auth = inject(AuthSession);
  if (!auth.enabled || auth.authenticated()) return true;
  void auth.login();
  return false;
};
