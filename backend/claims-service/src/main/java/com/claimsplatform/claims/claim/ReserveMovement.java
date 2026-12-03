package com.claimsplatform.claims.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One append-only ledger entry. Only {@link Claim} creates these, so the ledger and the cached total move together. */
@Entity
@Table(name = "reserve_movement")
public class ReserveMovement {

    @Id
    private UUID id;
    @Column(updatable = false)
    private UUID claimId;
    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private ReserveMovementType type;
    @Column(precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;
    @Column(updatable = false)
    private String currency;
    @Column(updatable = false)
    private String reason;
    @Column(updatable = false)
    private UUID createdBy;
    @Column(updatable = false)
    private Instant createdAt;

    protected ReserveMovement() {
    }

    ReserveMovement(UUID claimId, ReserveMovementType type, BigDecimal amount, String currency, String reason,
                    UUID createdBy, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.claimId = claimId;
        this.type = type;
        this.amount = amount;
        this.currency = currency;
        this.reason = reason;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public UUID id() { return id; }
    public UUID claimId() { return claimId; }
    public ReserveMovementType type() { return type; }
    public BigDecimal amount() { return amount; }
    public String currency() { return currency; }
}
