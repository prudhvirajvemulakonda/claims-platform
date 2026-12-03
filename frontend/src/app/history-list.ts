import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';

import { StatusChange } from './core/models';

@Component({
  selector: 'app-history',
  imports: [DatePipe],
  template: `
    <ol class="history">
      @for (h of history(); track $index) {
        <li>
          <span class="muted">{{ h.occurredAt | date: 'medium' }}</span>
          <strong>{{ h.toStatus.replace('_', ' ').toLowerCase() }}</strong>
          @if (h.reason) {
            <span>: {{ h.reason }}</span>
          }
        </li>
      }
    </ol>
  `,
})
export class HistoryList {
  readonly history = input.required<StatusChange[]>();
}
