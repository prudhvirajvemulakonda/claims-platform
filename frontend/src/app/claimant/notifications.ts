import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ClaimantApi } from '../core/claimant-api';
import { Notification } from '../core/models';
import { problemMessage } from '../core/problem';

@Component({
  selector: 'app-notifications',
  imports: [DatePipe, RouterLink],
  template: `
    <h1>Notifications</h1>
    @if (error()) {
      <p class="error">{{ error() }}</p>
    }
    @if (items(); as list) {
      @if (list.length === 0) {
        <p class="muted">No notifications yet.</p>
      }
      <ul class="list">
        @for (n of list; track n.id) {
          <li>
            <span class="muted">{{ n.createdAt | date: 'medium' }}</span>
            <a [routerLink]="['/claimant/claims', n.claimId]">{{ n.claimNumber }}</a>
            <p>{{ n.message }}</p>
          </li>
        }
      </ul>
    }
  `,
})
export class Notifications {
  protected readonly items = signal<Notification[] | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    inject(ClaimantApi)
      .notifications()
      .subscribe({
        next: (page) => this.items.set(page.content),
        error: (err) => this.error.set(problemMessage(err)),
      });
  }
}
