package com.claimsplatform.claims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts the app against a clean PostgreSQL 17, so Flyway runs every migration from scratch,
 * then checks the constraints the domain relies on.
 */
@SpringBootTest
@Testcontainers
class FlywayMigrationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void allMigrationsApplySuccessfully() {
        List<String> versions = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);

        assertThat(versions).containsExactly("1", "2", "3", "4", "5");
    }

    @Test
    void marketsAreSeeded() {
        List<String> markets = jdbc.queryForList(
                "select code || ':' || default_currency from market order by code", String.class);

        assertThat(markets).containsExactly("AU:AUD", "HK:HKD", "ID:IDR", "MY:MYR", "SG:SGD", "TH:THB");
    }

    @Test
    void claimNumberComesFromSequenceInExpectedFormat() {
        String first = jdbc.queryForObject("select next_claim_number('SG')", String.class);
        String second = jdbc.queryForObject("select next_claim_number('HK')", String.class);

        // At least 6 digits: another test in this class moves the shared sequence past 999999.
        assertThat(first).matches("CLM-SG-\\d{4}-\\d{6,}");
        assertThat(second).matches("CLM-HK-\\d{4}-\\d{6,}");
        assertThat(sequencePart(second)).isEqualTo(sequencePart(first) + 1);
    }

    @Test
    void claimNumberGrowsPastSixDigitsWithoutTruncating() {
        // Only ever moves the sequence forward, so numbers already issued in this run stay unique.
        jdbc.queryForObject("select setval('claim_number_seq', greatest(999999, last_value)) from claim_number_seq",
                Long.class);

        String next = jdbc.queryForObject("select next_claim_number('AU')", String.class);

        assertThat(next).matches("CLM-AU-\\d{4}-\\d{7,}");
    }

    @Test
    void claimRejectsUnknownMarket() {
        UUID claimant = insertUser("CLAIMANT");
        UUID policy = insertPolicy(claimant);

        assertThatThrownBy(() -> insertClaim(policy, claimant, "XX", "SGD"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void reserveMovementMustBeInClaimCurrency() {
        UUID claimant = insertUser("CLAIMANT");
        UUID claim = insertClaim(insertPolicy(claimant), claimant, "SG", "SGD");

        insertMovement(claim, "INITIAL", "1000.00", "SGD", claimant);

        assertThatThrownBy(() -> insertMovement(claim, "ADJUST", "50.00", "AUD", claimant))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void reserveMovementSignMustMatchType() {
        UUID claimant = insertUser("CLAIMANT");
        UUID claim = insertClaim(insertPolicy(claimant), claimant, "SG", "SGD");

        assertThatThrownBy(() -> insertMovement(claim, "INITIAL", "-1.00", "SGD", claimant))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertMovement(claim, "PAYMENT", "100.00", "SGD", claimant))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertMovement(claim, "ADJUST", "0.00", "SGD", claimant))
                .isInstanceOf(DataIntegrityViolationException.class);

        insertMovement(claim, "INITIAL", "1000.00", "SGD", claimant);
        insertMovement(claim, "PAYMENT", "-1000.00", "SGD", claimant);
    }

    @Test
    void onlyOneOpenInformationRequestPerClaim() {
        UUID claimant = insertUser("CLAIMANT");
        UUID officer = insertUser("CLAIMS_OFFICER");
        UUID claim = insertClaim(insertPolicy(claimant), claimant, "SG", "SGD");

        insertOpenInfoRequest(claim, officer);

        assertThatThrownBy(() -> insertOpenInfoRequest(claim, officer))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void outboxSeqIncreasesInInsertOrder() {
        UUID aggregate = UUID.randomUUID();
        for (int i = 0; i < 3; i++) {
            jdbc.update("""
                    insert into outbox_event (id, aggregate_type, aggregate_id, event_type, payload)
                    values (?, 'Claim', ?, ?, '{}'::jsonb)
                    """, UUID.randomUUID(), aggregate, "E" + i);
        }

        List<String> types = jdbc.queryForList(
                "select event_type from outbox_event where aggregate_id = ? order by seq", String.class, aggregate);

        assertThat(types).containsExactly("E0", "E1", "E2");
    }

    @Test
    void allTimestampColumnsAreTimestamptz() {
        List<String> withoutTimeZone = jdbc.queryForList("""
                select table_name || '.' || column_name from information_schema.columns
                where table_schema = 'public' and data_type = 'timestamp without time zone'
                  and table_name <> 'flyway_schema_history'
                """, String.class);

        assertThat(withoutTimeZone).isEmpty();
    }

    // --- fixtures -------------------------------------------------------------------------------

    private static long sequencePart(String claimNumber) {
        return Long.parseLong(claimNumber.substring(claimNumber.lastIndexOf('-') + 1));
    }

    private UUID insertUser(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into app_user (id, username, password_hash, role, market) values (?, ?, 'x', ?, 'SG')",
                id, "user-" + id, role);
        return id;
    }

    private UUID insertPolicy(UUID holder) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into policy (id, policy_number, holder_id, market, line, currency)
                values (?, ?, ?, 'SG', 'MOTOR', 'SGD')
                """, id, "POL-" + id, holder);
        return id;
    }

    private UUID insertClaim(UUID policy, UUID claimant, String market, String currency) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into claim (id, claim_number, policy_id, claimant_id, market, line, incident_date,
                                   description, status, currency, submitted_at, status_changed_at)
                values (?, next_claim_number('SG'), ?, ?, ?, 'MOTOR', current_date,
                        'rear-ended at junction', 'SUBMITTED', ?, now(), now())
                """, id, policy, claimant, market, currency);
        return id;
    }

    private void insertMovement(UUID claim, String type, String amount, String currency, UUID by) {
        jdbc.update("""
                insert into reserve_movement (id, claim_id, type, amount, currency, created_by, created_at)
                values (?, ?, ?, ?::numeric, ?, ?, now())
                """, UUID.randomUUID(), claim, type, amount, currency, by);
    }

    private void insertOpenInfoRequest(UUID claim, UUID officer) {
        jdbc.update("""
                insert into information_request (id, claim_id, question, requested_by, requested_at, status)
                values (?, ?, 'Please upload the police report', ?, now(), 'OPEN')
                """, UUID.randomUUID(), claim, officer);
    }
}
