// Hand-written to match the claims-service API records (no OpenAPI generator yet).

export type Role = 'CLAIMANT' | 'CLAIMS_OFFICER';

export type ClaimStatus =
  | 'SUBMITTED'
  | 'UNDER_REVIEW'
  | 'INFO_REQUESTED'
  | 'APPROVED'
  | 'DECLINED'
  | 'CLOSED'
  | 'WITHDRAWN';

export interface Me {
  username: string;
  role: Role;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
}

export interface Policy {
  id: string;
  policyNumber: string;
  line: string;
  market: string;
  currency: string;
}

export interface StatusChange {
  fromStatus: ClaimStatus | null;
  toStatus: ClaimStatus;
  reason: string | null;
  occurredAt: string;
}

export interface ClaimantClaimSummary {
  id: string;
  claimNumber: string;
  status: ClaimStatus;
  market: string;
  line: string;
  incidentDate: string;
  submittedAt: string;
  statusChangedAt: string;
}

export interface ClaimantClaimDetail extends ClaimantClaimSummary {
  policyNumber: string;
  description: string;
  openQuestion: string | null;
  history: StatusChange[];
}

export interface SubmitClaim {
  policyId: string;
  incidentDate: string;
  description: string;
}

export interface Notification {
  id: string;
  claimId: string;
  claimNumber: string;
  type: string;
  message: string;
  createdAt: string;
  readAt: string | null;
}

export interface StaffClaimSummary {
  id: string;
  claimNumber: string;
  status: ClaimStatus;
  market: string;
  line: string;
  incidentDate: string;
  submittedAt: string;
  statusChangedAt: string;
  assignedOfficerId: string | null;
  outstandingReserve: number;
  currency: string;
}

export interface StaffClaimDetail extends StaffClaimSummary {
  policyNumber: string;
  description: string;
  claimantId: string;
  openQuestion: string | null;
  history: StatusChange[];
}

/** Amounts go to the API as JSON numbers; the backend checks decimals per currency. */
export interface Money {
  amount: number;
  currency: string;
}
