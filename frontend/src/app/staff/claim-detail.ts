import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { Observable } from 'rxjs';

import { StaffClaimDetail } from '../core/models';
import { problemMessage } from '../core/problem';
import { StaffApi } from '../core/staff-api';
import { HistoryList } from '../history-list';
import { StatusBadge } from '../status-badge';

/** Buttons follow the claim's status; the backend still decides (wrong move = 409, not your claim = 403). */
@Component({
  selector: 'app-staff-claim-detail',
  imports: [DatePipe, CurrencyPipe, StatusBadge, HistoryList],
  template: `
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
    @if (claim(); as c) {
      <div class="page-head">
        <h1>{{ c.claimNumber }}</h1>
        <app-status [status]="c.status" />
      </div>
      <section class="card">
        <dl>
          <dt>Policy</dt><dd>{{ c.policyNumber }} ({{ c.line }}, {{ c.market }})</dd>
          <dt>Incident date</dt><dd>{{ c.incidentDate | date }}</dd>
          <dt>Submitted</dt><dd>{{ c.submittedAt | date: 'medium' }}</dd>
          <dt>Outstanding reserve</dt><dd>{{ c.outstandingReserve | currency: c.currency }}</dd>
          <dt>Description</dt><dd>{{ c.description }}</dd>
        </dl>
      </section>

      @switch (c.status) {
        @case ('UNDER_REVIEW') {
          <section class="card actions">
            <h2>Actions</h2>
            <div class="inline-form">
              <input #question placeholder="Question for the claimant" />
              <button (click)="run(api.requestInfo(c.id, question.value))" [disabled]="busy()">
                Request info
              </button>
            </div>
            <div class="inline-form">
              <input #settlement type="number" min="0" step="0.01" placeholder="Settlement" />
              <span class="muted">{{ c.currency }}</span>
              <button
                (click)="approve(c, settlement.value)"
                [disabled]="busy()"
              >
                Approve
              </button>
            </div>
            <div class="inline-form">
              <input #reason placeholder="Reason for declining" />
              <button class="danger" (click)="run(api.decline(c.id, reason.value))" [disabled]="busy()">
                Decline
              </button>
            </div>
          </section>
        }
        @case ('INFO_REQUESTED') {
          <section class="card highlight">
            <h2>Waiting on claimant</h2>
            <p>{{ c.openQuestion }}</p>
          </section>
        }
        @case ('APPROVED') {
          <section class="card actions">
            <h2>Actions</h2>
            <button (click)="run(api.close(c.id))" [disabled]="busy()">Close (settlement paid)</button>
          </section>
        }
      }

      <section class="card">
        <h2>History</h2>
        <app-history [history]="c.history" />
      </section>
    }
  `,
})
export class StaffClaimDetailPage {
  protected readonly api = inject(StaffApi);

  /** Route parameter (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly claim = signal<StaffClaimDetail | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    effect(() => this.load(this.id()));
  }

  approve(claim: StaffClaimDetail, amount: string): void {
    this.run(this.api.approve(claim.id, { amount: Number(amount), currency: claim.currency }));
  }

  run(action: Observable<unknown>): void {
    this.busy.set(true);
    this.error.set(null);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.load(this.id());
      },
      error: (err) => {
        this.busy.set(false);
        this.error.set(problemMessage(err));
      },
    });
  }

  private load(id: string): void {
    this.api.claim(id).subscribe({
      next: (claim) => this.claim.set(claim),
      error: (err) => this.error.set(problemMessage(err)),
    });
  }
}
