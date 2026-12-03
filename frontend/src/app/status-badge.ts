import { Component, input } from '@angular/core';

import { ClaimStatus } from './core/models';

@Component({
  selector: 'app-status',
  template: `<span [class]="'badge s-' + status().toLowerCase()">{{ label() }}</span>`,
})
export class StatusBadge {
  readonly status = input.required<ClaimStatus>();

  protected label() {
    return this.status().replace('_', ' ').toLowerCase();
  }
}
