package com.claimsplatform.claims.claim;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Audit row for one status move. Written by {@link ClaimService} in the same transaction as the move. */
@Entity
@Table(name = "claim_status_history")
public class ClaimStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private UUID claimId;
    @Enumerated(EnumType.STRING)
    private ClaimStatus fromStatus;
    @Enumerated(EnumType.STRING)
    private ClaimStatus toStatus;
    private UUID actorId;
    private String reason;
    private Instant occurredAt;

    protected ClaimStatusHistory() {
    }

    ClaimStatusHistory(UUID claimId, ClaimStatus fromStatus, ClaimStatus toStatus, UUID actorId, String reason,
                       Instant occurredAt) {
        this.claimId = claimId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorId = actorId;
        this.reason = reason;
        this.occurredAt = occurredAt;
    }
}
