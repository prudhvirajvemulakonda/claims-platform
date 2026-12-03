package com.claimsplatform.claims.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.common.Money;
import com.claimsplatform.claims.common.Role;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Claim aggregate. Status changes only through the business methods below, each of which asks
 * {@link ClaimStateMachine} for the target status; there is no status setter.
 * Reserve changes create a {@link ReserveMovement} and update {@code outstandingReserve} in the same call,
 * so the cached total always equals the ledger sum. The caller persists what these methods return.
 */
@Entity
@Table(name = "claim")
public class Claim {

    private static final Set<ClaimStatus> RESERVE_ADJUSTABLE = EnumSet.of(ClaimStatus.UNDER_REVIEW,
            ClaimStatus.INFO_REQUESTED);

    @Id
    private UUID id;
    @Column(updatable = false)
    private String claimNumber;
    @Column(updatable = false)
    private UUID policyId;
    @Column(updatable = false)
    private UUID claimantId;
    private UUID assignedOfficerId;
    @Column(updatable = false)
    private String market;
    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private ProductLine line;
    @Column(updatable = false)
    private LocalDate incidentDate;
    @Column(updatable = false)
    private String description;
    @Enumerated(EnumType.STRING)
    private ClaimStatus status;
    @Column(updatable = false)
    private String currency;
    @Column(precision = 19, scale = 2)
    private BigDecimal outstandingReserve;
    @Column(updatable = false)
    private Instant submittedAt;
    private Instant statusChangedAt;
    @Version
    private Long version;

    protected Claim() {
    }

    // --- creation -------------------------------------------------------------------------------

    static Claim submit(String claimNumber, Policy policy, Actor actor, LocalDate incidentDate, String description,
                        Instant now) {
        ClaimStatus initial = ClaimStateMachine.next(null, ClaimAction.SUBMIT, actor.role());
        if (!policy.holderId().equals(actor.id())) {
            throw new ActionNotPermittedException("Only the policy holder can claim on " + policy.policyNumber());
        }
        if (incidentDate == null) {
            throw new ClaimRuleViolationException("Incident date is required");
        }
        Claim claim = new Claim();
        claim.id = UUID.randomUUID();
        claim.claimNumber = claimNumber;
        claim.policyId = policy.id();
        claim.claimantId = actor.id();
        claim.market = policy.market();
        claim.line = policy.line();
        claim.incidentDate = incidentDate;
        claim.description = requireText(description, "Description");
        claim.currency = policy.currency();
        claim.outstandingReserve = new Money(BigDecimal.ZERO, Currency.getInstance(policy.currency())).amount();
        claim.status = initial;
        claim.submittedAt = now;
        claim.statusChangedAt = now;
        return claim;
    }

    // --- officer actions ------------------------------------------------------------------------

    ReserveMovement pickUp(Actor officer, Money initialReserve, Instant now) {
        ClaimStatus target = authorize(ClaimAction.PICK_UP, officer);
        BigDecimal amount = positiveAmountIn(initialReserve, "Initial reserve");
        assignedOfficerId = officer.id();
        moveTo(target, now);
        return moveReserveTo(amount, ReserveMovementType.INITIAL, officer, "Initial reserve", now).orElseThrow();
    }

    Optional<ReserveMovement> adjustReserve(Actor officer, Money newReserve, String reason, Instant now) {
        requireAssignedOfficer(officer);
        if (!RESERVE_ADJUSTABLE.contains(status)) {
            throw new ClaimRuleViolationException("Reserve can't be adjusted in status " + status);
        }
        BigDecimal amount = positiveAmountIn(newReserve, "Reserve");
        return moveReserveTo(amount, ReserveMovementType.ADJUST, officer, requireText(reason, "Reason"), now);
    }

    InformationRequest requestInfo(Actor officer, String question, Instant now) {
        ClaimStatus target = authorize(ClaimAction.REQUEST_INFO, officer);
        InformationRequest request = new InformationRequest(id, requireText(question, "Question"), officer.id(), now);
        moveTo(target, now);
        return request;
    }

    Optional<ReserveMovement> approve(Actor officer, Money settlement, Instant now) {
        ClaimStatus target = authorize(ClaimAction.APPROVE, officer);
        BigDecimal amount = positiveAmountIn(settlement, "Settlement");
        moveTo(target, now);
        return moveReserveTo(amount, ReserveMovementType.ADJUST, officer, "Settlement agreed", now);
    }

    Optional<ReserveMovement> decline(Actor officer, String reason, Instant now) {
        ClaimStatus target = authorize(ClaimAction.DECLINE, officer);
        String why = requireText(reason, "Reason");
        moveTo(target, now);
        return moveReserveTo(BigDecimal.ZERO, ReserveMovementType.RELEASE, officer, why, now);
    }

    Optional<ReserveMovement> close(Actor officer, Instant now) {
        ClaimStatus target = authorize(ClaimAction.CLOSE, officer);
        moveTo(target, now);
        return moveReserveTo(BigDecimal.ZERO, ReserveMovementType.PAYMENT, officer, "Settlement paid", now);
    }

    // --- claimant actions -----------------------------------------------------------------------

    void answerInfo(Actor claimant, Optional<InformationRequest> openRequest, String answer, Instant now) {
        ClaimStatus target = authorize(ClaimAction.ANSWER_INFO, claimant);
        InformationRequest request = openRequest
                .filter(r -> r.claimId().equals(id))
                .orElseThrow(() -> new ClaimRuleViolationException("Claim " + claimNumber + " has no open request"));
        request.answer(claimant.id(), requireText(answer, "Answer"), now);
        moveTo(target, now);
    }

    Optional<ReserveMovement> withdraw(Actor claimant, Instant now) {
        ClaimStatus target = authorize(ClaimAction.WITHDRAW, claimant);
        moveTo(target, now);
        return moveReserveTo(BigDecimal.ZERO, ReserveMovementType.RELEASE, claimant, "Withdrawn by claimant", now);
    }

    // --- rules ----------------------------------------------------------------------------------

    /** Ownership first (so a stranger learns nothing about the claim's state), then the state machine. */
    private ClaimStatus authorize(ClaimAction action, Actor actor) {
        if (actor.role() == Role.CLAIMANT && !claimantId.equals(actor.id())) {
            throw new ActionNotPermittedException("Claim " + claimNumber + " belongs to another claimant");
        }
        if (actor.role() == Role.CLAIMS_OFFICER && action != ClaimAction.PICK_UP) {
            requireAssignedOfficer(actor);
        }
        return ClaimStateMachine.next(status, action, actor.role());
    }

    private void requireAssignedOfficer(Actor actor) {
        if (actor.role() != Role.CLAIMS_OFFICER || !actor.id().equals(assignedOfficerId)) {
            throw new ActionNotPermittedException("Only the assigned officer can act on claim " + claimNumber);
        }
    }

    private void moveTo(ClaimStatus target, Instant now) {
        status = target;
        statusChangedAt = now;
    }

    private Optional<ReserveMovement> moveReserveTo(BigDecimal target, ReserveMovementType type, Actor actor,
                                                    String reason, Instant now) {
        BigDecimal delta = target.subtract(outstandingReserve);
        if (delta.signum() == 0) {
            return Optional.empty();
        }
        outstandingReserve = target;
        return Optional.of(new ReserveMovement(id, type, delta, currency, reason, actor.id(), now));
    }

    private BigDecimal positiveAmountIn(Money money, String what) {
        if (!money.currency().getCurrencyCode().equals(currency)) {
            throw new ClaimRuleViolationException(
                    what + " must be in " + currency + ", got " + money.currency().getCurrencyCode());
        }
        if (!money.isPositive()) {
            throw new ClaimRuleViolationException(what + " must be greater than zero");
        }
        return money.amount();
    }

    private static String requireText(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new ClaimRuleViolationException(what + " is required");
        }
        return value.strip();
    }

    // --- read access ----------------------------------------------------------------------------

    public UUID id() { return id; }
    public String claimNumber() { return claimNumber; }
    public UUID claimantId() { return claimantId; }
    public UUID assignedOfficerId() { return assignedOfficerId; }
    public ClaimStatus status() { return status; }
    public String currency() { return currency; }
    public BigDecimal outstandingReserve() { return outstandingReserve; }
}
