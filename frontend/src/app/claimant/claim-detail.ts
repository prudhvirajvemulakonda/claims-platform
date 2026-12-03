import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ClaimantApi } from '../core/claimant-api';
import { ClaimantClaimDetail } from '../core/models';
import { problemMessage } from '../core/problem';
import { HistoryList } from '../history-list';
import { StatusBadge } from '../status-badge';

@Component({
  selector: 'app-claimant-claim-detail',
  imports: [DatePipe, FormsModule, StatusBadge, HistoryList],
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
          <dt>Description</dt><dd>{{ c.description }}</dd>
        </dl>
      </section>

      @if (c.openQuestion) {
        <section class="card highlight">
          <h2>We need more information</h2>
          <p>{{ c.openQuestion }}</p>
          <textarea rows="4" [(ngModel)]="answer" placeholder="Your answer"></textarea>
          <button (click)="sendAnswer(c.id)" [disabled]="!answer().trim() || busy()">Send answer</button>
        </section>
      }

      <section class="card">
        <h2>History</h2>
        <app-history [history]="c.history" />
      </section>
    }
  `,
})
export class ClaimantClaimDetailPage {
  private readonly api = inject(ClaimantApi);

  /** Route parameter (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly claim = signal<ClaimantClaimDetail | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly answer = signal('');

  constructor() {
    effect(() => this.load(this.id()));
  }

  sendAnswer(id: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.answer(id, this.answer()).subscribe({
      next: (claim) => {
        this.claim.set(claim);
        this.answer.set('');
        this.busy.set(false);
      },
      error: (err) => {
        this.error.set(problemMessage(err));
        this.busy.set(false);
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
