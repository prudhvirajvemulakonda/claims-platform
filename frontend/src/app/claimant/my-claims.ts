import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ClaimantApi } from '../core/claimant-api';
import { ClaimantClaimSummary } from '../core/models';
import { problemMessage } from '../core/problem';
import { StatusBadge } from '../status-badge';

@Component({
  selector: 'app-my-claims',
  imports: [RouterLink, DatePipe, StatusBadge],
  template: `
    <div class="page-head">
      <h1>My claims</h1>
      <a class="button" routerLink="/claimant/new">New claim</a>
    </div>
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
    @if (claims(); as list) {
      @if (list.length === 0) {
        <p class="muted">No claims yet.</p>
      } @else {
        <table>
          <thead>
            <tr><th>Claim</th><th>Status</th><th>Line</th><th>Incident</th><th>Submitted</th></tr>
          </thead>
          <tbody>
            @for (c of list; track c.id) {
              <tr>
                <td><a [routerLink]="['/claimant/claims', c.id]">{{ c.claimNumber }}</a></td>
                <td><app-status [status]="c.status" /></td>
                <td>{{ c.line }}</td>
                <td>{{ c.incidentDate | date }}</td>
                <td>{{ c.submittedAt | date: 'medium' }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    }
  `,
})
export class MyClaims {
  protected readonly claims = signal<ClaimantClaimSummary[] | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    inject(ClaimantApi)
      .claims()
      .subscribe({
        next: (page) => this.claims.set(page.content),
        error: (err) => this.error.set(problemMessage(err)),
      });
  }
}
