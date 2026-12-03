import { Routes } from '@angular/router';

export const STAFF_ROUTES: Routes = [
  { path: '', loadComponent: () => import('./queues').then((m) => m.Queues) },
  { path: 'claims/:id', loadComponent: () => import('./claim-detail').then((m) => m.StaffClaimDetailPage) },
];
