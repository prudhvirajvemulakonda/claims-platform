package com.claimsplatform.claims.query;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StaffClaimSummary(UUID id, String claimNumber, String status, String market, String line,
                                LocalDate incidentDate, Instant submittedAt, Instant statusChangedAt,
                                UUID assignedOfficerId, BigDecimal outstandingReserve, String currency) {
}
