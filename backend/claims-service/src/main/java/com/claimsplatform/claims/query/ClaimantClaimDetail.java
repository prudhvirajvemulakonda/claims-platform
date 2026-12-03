package com.claimsplatform.claims.query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** One claim for its claimant, with status history and the open question (if any). No reserve. */
public record ClaimantClaimDetail(UUID id, String claimNumber, String policyNumber, String status, String market,
                                  String line, LocalDate incidentDate, String description, Instant submittedAt,
                                  Instant statusChangedAt, String openQuestion, List<StatusChange> history) {

    public record StatusChange(String fromStatus, String toStatus, String reason, Instant occurredAt) {
    }
}
