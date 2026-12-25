import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthSession } from '../services/auth-session';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const gateway = new URL(environment.apiBaseUrl);
  const target = new URL(request.url, window.location.origin);
  if (target.origin !== gateway.origin || !environment.auth.enabled) return next(request);
  const auth = inject(AuthSession);
  return from(auth.token()).pipe(
    switchMap((token) =>
      next(token ? request.clone({ setHeaders: { Authorization: 'Bearer ' + token } }) : request),
    ),
  );
};
