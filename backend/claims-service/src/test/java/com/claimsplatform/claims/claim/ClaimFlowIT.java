package com.claimsplatform.claims.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.common.Money;
import com.claimsplatform.claims.common.Role;

/**
 * Runs claims through ClaimService against real PostgreSQL. After every step it checks that the
 * reserve ledger sum equals the cached outstanding_reserve, for every claim in the database.
 */
@SpringBootTest
@Testcontainers
class ClaimFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    ClaimService claims;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void happyPathSubmitPickUpRequestInfoAnswerApproveClose() {
        Actor claimant = user(Role.CLAIMANT);
        Actor officer = user(Role.CLAIMS_OFFICER);
        UUID policy = policy(claimant, "SG", "SGD");

        ClaimSnapshot claim = claims.submit(claimant, policy, LocalDate.now().minusDays(2), "Rear-ended at a junction");
        assertThat(claim.claimNumber()).matches("CLM-SG-\\d{4}-\\d{6,}");
        assertStep(claim.id(), ClaimStatus.SUBMITTED, "0.00");

        claims.pickUp(officer, claim.id(), Money.of("5000", "SGD"));
        assertStep(claim.id(), ClaimStatus.UNDER_REVIEW, "5000.00");

        claims.requestInfo(officer, claim.id(), "Please upload the police report");
        assertStep(claim.id(), ClaimStatus.INFO_REQUESTED, "5000.00");

        claims.answerInfo(claimant, claim.id(), "Report attached, ref 12345");
        assertStep(claim.id(), ClaimStatus.UNDER_REVIEW, "5000.00");

        claims.approve(officer, claim.id(), Money.of("4200", "SGD"));
        assertStep(claim.id(), ClaimStatus.APPROVED, "4200.00");

        claims.close(officer, claim.id());
        assertStep(claim.id(), ClaimStatus.CLOSED, "0.00");

        assertThat(history(claim.id())).containsExactly(
                "-:SUBMITTED", "SUBMITTED:UNDER_REVIEW", "UNDER_REVIEW:INFO_REQUESTED",
                "INFO_REQUESTED:UNDER_REVIEW", "UNDER_REVIEW:APPROVED", "APPROVED:CLOSED");
        assertThat(outboxTypes(claim.id())).containsExactly(
                "CLAIM_SUBMITTED", "CLAIM_PICKED_UP", "INFO_REQUESTED", "INFO_PROVIDED", "CLAIM_APPROVED",
                "CLAIM_CLOSED");
        assertThat(movements(claim.id())).containsExactlyInAnyOrder(
                "INITIAL:5000.00", "ADJUST:-800.00", "PAYMENT:-4200.00");
        assertThat(jdbc.queryForObject(
                "select status from information_request where claim_id = ?", String.class, claim.id()))
                .isEqualTo("ANSWERED");
        assertOutboxPayloadsCarryTheirEventId(claim.id());
    }

    @Test
    void declineReleasesTheReserve() {
        Actor claimant = user(Role.CLAIMANT);
        Actor officer = user(Role.CLAIMS_OFFICER);
        ClaimSnapshot claim = claims.submit(claimant, policy(claimant, "ID", "IDR"), LocalDate.now(),
                "Water damage in kitchen");

        claims.pickUp(officer, claim.id(), Money.of("15000000.50", "IDR"));
        assertStep(claim.id(), ClaimStatus.UNDER_REVIEW, "15000000.50");

        claims.decline(officer, claim.id(), "Damage predates policy start");
        assertStep(claim.id(), ClaimStatus.DECLINED, "0.00");

        assertThat(movements(claim.id())).containsExactlyInAnyOrder("INITIAL:15000000.50", "RELEASE:-15000000.50");
        assertThat(outboxTypes(claim.id())).containsExactly("CLAIM_SUBMITTED", "CLAIM_PICKED_UP", "CLAIM_DECLINED");
    }

    @Test
    void anotherClaimantCannotAnswerSomeoneElsesInformationRequest() {
        Actor owner = user(Role.CLAIMANT);
        Actor stranger = user(Role.CLAIMANT);
        Actor officer = user(Role.CLAIMS_OFFICER);
        ClaimSnapshot claim = claims.submit(owner, policy(owner, "SG", "SGD"), LocalDate.now(), "Windscreen chip");
        claims.pickUp(officer, claim.id(), Money.of("300", "SGD"));
        claims.requestInfo(officer, claim.id(), "Photo of the damage?");

        assertThatThrownBy(() -> claims.answerInfo(stranger, claim.id(), "not mine to answer"))
                .isInstanceOf(ActionNotPermittedException.class);

        assertStep(claim.id(), ClaimStatus.INFO_REQUESTED, "300.00");
        assertThat(jdbc.queryForObject(
                "select status from information_request where claim_id = ?", String.class, claim.id()))
                .isEqualTo("OPEN");
        assertThat(outboxTypes(claim.id())).containsExactly("CLAIM_SUBMITTED", "CLAIM_PICKED_UP", "INFO_REQUESTED");
    }

    // --- checks ---------------------------------------------------------------------------------

    private void assertStep(UUID claimId, ClaimStatus expectedStatus, String expectedOutstanding) {
        assertThat(jdbc.queryForObject("select status from claim where id = ?", String.class, claimId))
                .isEqualTo(expectedStatus.name());
        assertThat(jdbc.queryForObject("select outstanding_reserve from claim where id = ?", BigDecimal.class, claimId))
                .isEqualByComparingTo(expectedOutstanding);
        assertLedgerMatchesCachedOutstandingForAllClaims();
    }

    private void assertLedgerMatchesCachedOutstandingForAllClaims() {
        List<String> mismatches = jdbc.queryForList("""
                select c.claim_number || ' cached=' || c.outstanding_reserve || ' ledger=' || coalesce(l.total, 0)
                from claim c
                left join (select claim_id, sum(amount) as total from reserve_movement group by claim_id) l
                       on l.claim_id = c.id
                where c.outstanding_reserve <> coalesce(l.total, 0)
                """, String.class);
        assertThat(mismatches).as("claims where ledger sum != outstanding_reserve").isEmpty();
    }

    private void assertOutboxPayloadsCarryTheirEventId(UUID claimId) {
        Integer wrong = jdbc.queryForObject("""
                select count(*) from outbox_event
                where aggregate_id = ? and (payload ->> 'eventId')::uuid <> id
                """, Integer.class, claimId);
        assertThat(wrong).isZero();
    }

    private List<String> history(UUID claimId) {
        return jdbc.queryForList("""
                select coalesce(from_status, '-') || ':' || to_status
                from claim_status_history where claim_id = ? order by id
                """, String.class, claimId);
    }

    private List<String> outboxTypes(UUID claimId) {
        return jdbc.queryForList("select event_type from outbox_event where aggregate_id = ? order by seq",
                String.class, claimId);
    }

    private List<String> movements(UUID claimId) {
        return jdbc.queryForList("select type || ':' || amount from reserve_movement where claim_id = ?",
                String.class, claimId);
    }

    // --- fixtures -------------------------------------------------------------------------------

    private Actor user(Role role) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into app_user (id, username, password_hash, role, market) values (?, ?, 'x', ?, 'SG')",
                id, "user-" + id, role.name());
        return new Actor(id, role);
    }

    private UUID policy(Actor holder, String market, String currency) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into policy (id, policy_number, holder_id, market, line, currency)
                values (?, ?, ?, ?, 'MOTOR', ?)
                """, id, "POL-" + id, holder.id(), market, currency);
        return id;
    }
}
