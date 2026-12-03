import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

import { ClaimantClaimDetail, ClaimantClaimSummary, Notification, Page, Policy, SubmitClaim } from './models';

@Injectable({ providedIn: 'root' })
export class ClaimantApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/claimant';

  policies() {
    return this.http.get<Policy[]>(`${this.base}/policies`);
  }

  claims() {
    return this.http.get<Page<ClaimantClaimSummary>>(`${this.base}/claims`, { params: { size: 100 } });
  }

  claim(id: string) {
    return this.http.get<ClaimantClaimDetail>(`${this.base}/claims/${id}`);
  }

  submit(body: SubmitClaim) {
    return this.http.post<ClaimantClaimDetail>(`${this.base}/claims`, body);
  }

  answer(id: string, answer: string) {
    return this.http.post<ClaimantClaimDetail>(`${this.base}/claims/${id}/info-answer`, { answer });
  }

  notifications() {
    return this.http.get<Page<Notification>>(`${this.base}/notifications`, { params: { size: 100 } });
  }
}
