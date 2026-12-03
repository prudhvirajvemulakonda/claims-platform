package com.claimsplatform.claims.claim;

import java.math.BigDecimal;
import java.util.UUID;

/** What ClaimService returns: never the entity itself. */
public record ClaimSnapshot(UUID id, String claimNumber, ClaimStatus status, UUID claimantId, UUID assignedOfficerId,
                            BigDecimal outstandingReserve, String currency) {

    static ClaimSnapshot of(Claim claim) {
        return new ClaimSnapshot(claim.id(), claim.claimNumber(), claim.status(), claim.claimantId(),
                claim.assignedOfficerId(), claim.outstandingReserve(), claim.currency());
    }
}
