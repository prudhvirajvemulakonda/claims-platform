import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';

import { AuthService } from './auth.service';
import { Role } from './models';

/** UX only: the backend enforces roles and ownership on every call. */
export function roleGuard(role: Role): CanMatchFn {
  return () => {
    const auth = inject(AuthService);
    return auth.role() === role ? true : inject(Router).createUrlTree(['/login']);
  };
}
