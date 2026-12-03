import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

import { Money, Page, StaffClaimDetail, StaffClaimSummary } from './models';

@Injectable({ providedIn: 'root' })
export class StaffApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/staff/claims';

  unassigned() {
    return this.http.get<Page<StaffClaimSummary>>(`${this.base}/unassigned`, { params: { size: 100 } });
  }

  mine() {
    return this.http.get<Page<StaffClaimSummary>>(`${this.base}/mine`, { params: { size: 100 } });
  }

  claim(id: string) {
    return this.http.get<StaffClaimDetail>(`${this.base}/${id}`);
  }

  pickUp(id: string, initialReserve: Money) {
    return this.http.post(`${this.base}/${id}/pick-up`, { initialReserve });
  }

  requestInfo(id: string, question: string) {
    return this.http.post(`${this.base}/${id}/request-info`, { question });
  }

  approve(id: string, settlement: Money) {
    return this.http.post(`${this.base}/${id}/approve`, { settlement });
  }

  decline(id: string, reason: string) {
    return this.http.post(`${this.base}/${id}/decline`, { reason });
  }

  close(id: string) {
    return this.http.post(`${this.base}/${id}/close`, {});
  }
}
