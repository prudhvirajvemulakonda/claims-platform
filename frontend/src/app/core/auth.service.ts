import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';

import { Me, Role } from './models';

interface Session {
  username: string;
  password: string;
  role: Role;
}

/**
 * Credentials live in memory only (a signal), never in storage: a reload logs the user out.
 * HTTP Basic stands in for OIDC (see docs/decisions.md, ADR-004).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(null);

  readonly username = computed(() => this.session()?.username ?? null);
  readonly role = computed(() => this.session()?.role ?? null);

  /** Checks the credentials with one call to /api/me and keeps them only if they work. */
  login(username: string, password: string): Observable<Me> {
    const headers = { Authorization: basicHeader(username, password) };
    return this.http
      .get<Me>('/api/me', { headers })
      .pipe(tap((me) => this.session.set({ username: me.username, password, role: me.role })));
  }

  logout(): void {
    this.session.set(null);
    this.router.navigate(['/login']);
  }

  authorizationHeader(): string | null {
    const s = this.session();
    return s ? basicHeader(s.username, s.password) : null;
  }

  homeFor(role: Role): string {
    return role === 'CLAIMANT' ? '/claimant' : '/staff';
  }
}

function basicHeader(username: string, password: string): string {
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  return 'Basic ' + btoa(String.fromCharCode(...bytes));
}
