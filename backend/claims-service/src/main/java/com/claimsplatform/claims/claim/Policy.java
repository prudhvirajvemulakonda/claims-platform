package com.claimsplatform.claims.claim;

import java.util.UUID;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Read-only view of a seeded policy. Policies are reference data in this service. */
@Entity
@Immutable
@Table(name = "policy")
public class Policy {

    @Id
    private UUID id;
    private String policyNumber;
    private UUID holderId;
    private String market;
    @Enumerated(EnumType.STRING)
    private ProductLine line;
    private String currency;

    protected Policy() {
    }

    Policy(UUID id, String policyNumber, UUID holderId, String market, ProductLine line, String currency) {
        this.id = id;
        this.policyNumber = policyNumber;
        this.holderId = holderId;
        this.market = market;
        this.line = line;
        this.currency = currency;
    }

    public UUID id() { return id; }
    public String policyNumber() { return policyNumber; }
    public UUID holderId() { return holderId; }
    public String market() { return market; }
    public ProductLine line() { return line; }
    public String currency() { return currency; }
}
