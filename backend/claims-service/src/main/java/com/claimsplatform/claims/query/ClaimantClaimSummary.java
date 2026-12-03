package com.claimsplatform.claims.query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** What a claimant sees in their list. No reserve: case reserves are the insurer's internal estimate. */
public record ClaimantClaimSummary(UUID id, String claimNumber, String status, String market, String line,
                                   LocalDate incidentDate, Instant submittedAt, Instant statusChangedAt) {
}
