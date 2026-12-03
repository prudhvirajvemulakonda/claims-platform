import { Routes } from '@angular/router';

import { roleGuard } from './core/role.guard';
import { Login } from './login/login';

export const routes: Routes = [
  { path: 'login', component: Login },
  {
    path: 'claimant',
    canMatch: [roleGuard('CLAIMANT')],
    loadChildren: () => import('./claimant/claimant.routes').then((m) => m.CLAIMANT_ROUTES),
  },
  {
    path: 'staff',
    canMatch: [roleGuard('CLAIMS_OFFICER')],
    loadChildren: () => import('./staff/staff.routes').then((m) => m.STAFF_ROUTES),
  },
  { path: '**', redirectTo: 'login' },
];
