package com.claimsplatform.claims.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Outbox payload for every claim event. {@code eventId} equals the outbox row id. */
public record ClaimEvent(
        UUID eventId,
        ClaimEventType type,
        UUID claimId,
        String claimNumber,
        UUID claimantId,
        UUID assignedOfficerId,
        ClaimStatus fromStatus,
        ClaimStatus toStatus,
        BigDecimal outstandingReserve,
        String currency,
        UUID actorId,
        String detail,
        Instant occurredAt) {
}
