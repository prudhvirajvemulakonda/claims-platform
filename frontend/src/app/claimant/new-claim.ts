import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';

import { ClaimantApi } from '../core/claimant-api';
import { Policy } from '../core/models';
import { problemMessage } from '../core/problem';

@Component({
  selector: 'app-new-claim',
  imports: [ReactiveFormsModule],
  template: `
    <section class="card narrow">
      <h1>New claim</h1>
      <form [formGroup]="form" (ngSubmit)="submit()">
        <label>
          Policy
          <select formControlName="policyId">
            <option value="" disabled>Choose a policy</option>
            @for (p of policies(); track p.id) {
              <option [value]="p.id">{{ p.policyNumber }} · {{ p.line }} · {{ p.currency }}</option>
            }
          </select>
        </label>
        <label>Incident date <input type="date" formControlName="incidentDate" [max]="today" /></label>
        <label>What happened? <textarea rows="5" formControlName="description"></textarea></label>
        @if (error()) {
          <p class="error">{{ error() }}</p>
        }
        <button type="submit" [disabled]="form.invalid || busy()">Submit claim</button>
      </form>
    </section>
  `,
})
export class NewClaim {
  private readonly api = inject(ClaimantApi);
  private readonly router = inject(Router);

  protected readonly today = new Date().toISOString().slice(0, 10);
  protected readonly policies = signal<Policy[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    policyId: ['', Validators.required],
    incidentDate: ['', Validators.required],
    description: ['', [Validators.required, Validators.maxLength(4000)]],
  });

  constructor() {
    this.api.policies().subscribe({
      next: (list) => this.policies.set(list),
      error: (err) => this.error.set(problemMessage(err)),
    });
  }

  submit(): void {
    this.busy.set(true);
    this.error.set(null);
    this.api.submit(this.form.getRawValue()).subscribe({
      next: (claim) => this.router.navigate(['/claimant/claims', claim.id]),
      error: (err) => {
        this.busy.set(false);
        this.error.set(problemMessage(err));
      },
    });
  }
}
