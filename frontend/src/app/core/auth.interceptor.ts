import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';

import { AuthService } from './auth.service';

/** Adds the Basic header to /api calls. A 401 on a logged-in call means the session is gone: log out. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const header = auth.authorizationHeader();
  const isApi = req.url.startsWith('/api');
  const request =
    isApi && header && !req.headers.has('Authorization')
      ? req.clone({ setHeaders: { Authorization: header } })
      : req;

  return next(request).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401 && header && isApi) {
        auth.logout();
      }
      return throwError(() => err);
    }),
  );
};
