package com.claimsplatform.claims.query;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** One claim for claims staff: includes the reserve, the claimant and the full status history. */
public record StaffClaimDetail(UUID id, String claimNumber, String policyNumber, String status, String market,
                               String line, LocalDate incidentDate, String description, UUID claimantId,
                               UUID assignedOfficerId, BigDecimal outstandingReserve, String currency,
                               Instant submittedAt, Instant statusChangedAt, String openQuestion,
                               List<ClaimantClaimDetail.StatusChange> history) {
}
