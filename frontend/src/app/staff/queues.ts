import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { StaffClaimSummary } from '../core/models';
import { problemMessage } from '../core/problem';
import { StaffApi } from '../core/staff-api';
import { StatusBadge } from '../status-badge';

@Component({
  selector: 'app-queues',
  imports: [RouterLink, DatePipe, CurrencyPipe, StatusBadge],
  template: `
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }

    <h1>Unassigned</h1>
    @if (unassigned(); as list) {
      @if (list.length === 0) {
        <p class="muted">Nothing waiting.</p>
      } @else {
        <table>
          <thead>
            <tr><th>Claim</th><th>Market</th><th>Line</th><th>Submitted</th><th>Initial reserve</th></tr>
          </thead>
          <tbody>
            @for (c of list; track c.id) {
              <tr>
                <td><a [routerLink]="['/staff/claims', c.id]">{{ c.claimNumber }}</a></td>
                <td>{{ c.market }}</td>
                <td>{{ c.line }}</td>
                <td>{{ c.submittedAt | date: 'medium' }}</td>
                <td class="inline-form">
                  <input #amount type="number" min="0" step="0.01" placeholder="Amount" />
                  <span class="muted">{{ c.currency }}</span>
                  <button (click)="pickUp(c, amount.value)" [disabled]="busy()">Pick up</button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    }

    <h1>My claims</h1>
    @if (mine(); as list) {
      @if (list.length === 0) {
        <p class="muted">No open claims assigned to you.</p>
      } @else {
        <table>
          <thead>
            <tr><th>Claim</th><th>Status</th><th>Market</th><th>Line</th><th>Outstanding reserve</th><th>Last change</th></tr>
          </thead>
          <tbody>
            @for (c of list; track c.id) {
              <tr>
                <td><a [routerLink]="['/staff/claims', c.id]">{{ c.claimNumber }}</a></td>
                <td><app-status [status]="c.status" /></td>
                <td>{{ c.market }}</td>
                <td>{{ c.line }}</td>
                <td class="num">{{ c.outstandingReserve | currency: c.currency }}</td>
                <td>{{ c.statusChangedAt | date: 'medium' }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    }
  `,
})
export class Queues {
  private readonly api = inject(StaffApi);

  protected readonly unassigned = signal<StaffClaimSummary[] | null>(null);
  protected readonly mine = signal<StaffClaimSummary[] | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    this.reload();
  }

  pickUp(claim: StaffClaimSummary, amount: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.pickUp(claim.id, { amount: Number(amount), currency: claim.currency }).subscribe({
      next: () => {
        this.busy.set(false);
        this.reload();
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(problemMessage(err));
      },
    });
  }

  private reload(): void {
    const fail = (err: unknown) => this.error.set(problemMessage(err));
    this.api.unassigned().subscribe({ next: (p) => this.unassigned.set(p.content), error: fail });
    this.api.mine().subscribe({ next: (p) => this.mine.set(p.content), error: fail });
  }
}
