package com.claimsplatform.claims.claim;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "information_request")
public class InformationRequest {

    @Id
    private UUID id;
    private UUID claimId;
    private String question;
    private UUID requestedBy;
    private Instant requestedAt;
    private String answer;
    private UUID answeredBy;
    private Instant answeredAt;
    @Enumerated(EnumType.STRING)
    private InformationRequestStatus status;

    protected InformationRequest() {
    }

    InformationRequest(UUID claimId, String question, UUID requestedBy, Instant requestedAt) {
        this.id = UUID.randomUUID();
        this.claimId = claimId;
        this.question = question;
        this.requestedBy = requestedBy;
        this.requestedAt = requestedAt;
        this.status = InformationRequestStatus.OPEN;
    }

    /** Called by {@link Claim#answerInfo}, which checks the actor and the claim's status first. */
    void answer(UUID by, String text, Instant at) {
        if (status != InformationRequestStatus.OPEN) {
            throw new ClaimRuleViolationException("Information request " + id + " is already answered");
        }
        this.answer = text;
        this.answeredBy = by;
        this.answeredAt = at;
        this.status = InformationRequestStatus.ANSWERED;
    }

    public UUID id() { return id; }
    public UUID claimId() { return claimId; }
    public InformationRequestStatus status() { return status; }
}
