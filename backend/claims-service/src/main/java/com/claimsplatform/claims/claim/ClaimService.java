package com.claimsplatform.claims.claim;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.common.Money;
import com.claimsplatform.claims.common.Role;
import com.claimsplatform.claims.outbox.OutboxWriter;

import jakarta.persistence.EntityManager;

/**
 * Claim use cases. Each public method is one transaction that applies the move on {@link Claim},
 * saves any reserve movement, writes a status-history row and an outbox event, so they commit
 * together or not at all. Optimistic locking (@Version on Claim) rejects concurrent changes.
 */
@Service
public class ClaimService {

    private static final String AGGREGATE_TYPE = "Claim";

    private final EntityManager entityManager;
    private final OutboxWriter outbox;
    private final Clock clock;

    public ClaimService(EntityManager entityManager, OutboxWriter outbox, Clock clock) {
        this.entityManager = entityManager;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public ClaimSnapshot submit(Actor claimant, UUID policyId, LocalDate incidentDate, String description) {
        Policy policy = Optional.ofNullable(entityManager.find(Policy.class, policyId))
                .orElseThrow(() -> new NotFoundException("Policy " + policyId + " not found"));
        Instant now = clock.instant();
        Claim claim = Claim.submit(nextClaimNumber(policy.market()), policy, claimant, incidentDate, description, now);
        entityManager.persist(claim);
        recordMove(claim, null, ClaimAction.SUBMIT, claimant, null, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot pickUp(Actor officer, UUID claimId, Money initialReserve) {
        Claim claim = load(claimId, officer);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        entityManager.persist(claim.pickUp(officer, initialReserve, now));
        recordMove(claim, from, ClaimAction.PICK_UP, officer, null, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot adjustReserve(Actor officer, UUID claimId, Money newReserve, String reason) {
        Claim claim = load(claimId, officer);
        Instant now = clock.instant();
        Optional<ReserveMovement> movement = claim.adjustReserve(officer, newReserve, reason, now);
        movement.ifPresent(m -> {
            entityManager.persist(m);
            writeEvent(claim, ClaimEventType.RESERVE_ADJUSTED, claim.status(), officer, reason, now);
        });
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot requestInfo(Actor officer, UUID claimId, String question) {
        Claim claim = load(claimId, officer);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        entityManager.persist(claim.requestInfo(officer, question, now));
        recordMove(claim, from, ClaimAction.REQUEST_INFO, officer, question, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot answerInfo(Actor claimant, UUID claimId, String answer) {
        Claim claim = load(claimId, claimant);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        claim.answerInfo(claimant, openRequest(claimId), answer, now);
        recordMove(claim, from, ClaimAction.ANSWER_INFO, claimant, null, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot approve(Actor officer, UUID claimId, Money settlement) {
        Claim claim = load(claimId, officer);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        claim.approve(officer, settlement, now).ifPresent(entityManager::persist);
        recordMove(claim, from, ClaimAction.APPROVE, officer, null, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot decline(Actor officer, UUID claimId, String reason) {
        Claim claim = load(claimId, officer);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        claim.decline(officer, reason, now).ifPresent(entityManager::persist);
        recordMove(claim, from, ClaimAction.DECLINE, officer, reason, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot close(Actor officer, UUID claimId, String note) {
        Claim claim = load(claimId, officer);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        claim.close(officer, now).ifPresent(entityManager::persist);
        recordMove(claim, from, ClaimAction.CLOSE, officer, note, now);
        return ClaimSnapshot.of(claim);
    }

    @Transactional
    public ClaimSnapshot withdraw(Actor claimant, UUID claimId, String reason) {
        Claim claim = load(claimId, claimant);
        ClaimStatus from = claim.status();
        Instant now = clock.instant();
        claim.withdraw(claimant, now).ifPresent(entityManager::persist);
        recordMove(claim, from, ClaimAction.WITHDRAW, claimant, reason, now);
        return ClaimSnapshot.of(claim);
    }

    // --- helpers --------------------------------------------------------------------------------

    /**
     * A claimant only ever finds their own claims: someone else's claim is reported exactly like a missing one,
     * so its existence isn't revealed. {@link Claim} checks ownership again as a second line of defence.
     */
    private Claim load(UUID claimId, Actor actor) {
        return Optional.ofNullable(entityManager.find(Claim.class, claimId))
                .filter(c -> actor.role() != Role.CLAIMANT || c.claimantId().equals(actor.id()))
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
    }

    private Optional<InformationRequest> openRequest(UUID claimId) {
        return entityManager.createQuery("""
                        select r from InformationRequest r
                        where r.claimId = :claimId and r.status = :open
                        """, InformationRequest.class)
                .setParameter("claimId", claimId)
                .setParameter("open", InformationRequestStatus.OPEN)
                .getResultStream()
                .findFirst();
    }

    /** From the database sequence; never max()+1. */
    private String nextClaimNumber(String market) {
        return (String) entityManager.createNativeQuery("select next_claim_number(:market)")
                .setParameter("market", market)
                .getSingleResult();
    }

    private void recordMove(Claim claim, ClaimStatus from, ClaimAction action, Actor actor, String detail,
                            Instant now) {
        entityManager.persist(new ClaimStatusHistory(claim.id(), from, claim.status(), actor.id(), detail, now));
        writeEvent(claim, ClaimEventType.forAction(action), from, actor, detail, now);
    }

    private void writeEvent(Claim claim, ClaimEventType type, ClaimStatus from, Actor actor, String detail,
                            Instant now) {
        UUID eventId = UUID.randomUUID();
        ClaimEvent event = new ClaimEvent(eventId, type, claim.id(), claim.claimNumber(), claim.claimantId(),
                claim.assignedOfficerId(), from, claim.status(), claim.outstandingReserve(), claim.currency(),
                actor.id(), detail, now);
        outbox.write(eventId, AGGREGATE_TYPE, claim.id(), type.name(), event, now);
    }
}
