package com.claimsplatform.claims.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.claimsplatform.claims.claim.ClaimService;
import com.claimsplatform.claims.claim.ClaimSnapshot;
import com.claimsplatform.claims.common.Actor;
import com.claimsplatform.claims.common.Money;
import com.claimsplatform.claims.common.Role;

/**
 * Outbox -> Kafka -> notification consumer, end to end with real PostgreSQL and Kafka.
 * The containers are Spring beans and the context is closed after this class, so the poller and the
 * listener stop before the containers do (no errors or slow shutdown from a vanished broker/database).
 */
@SpringBootTest(properties = {
        "app.outbox.publisher.enabled=true",
        "app.outbox.publisher.poll-interval-ms=200",
        "app.notifications.consumer.enabled=true",
        "spring.kafka.admin.auto-create=true"})
@Import(KafkaNotificationIT.Containers.class)
@DirtiesContext
class KafkaNotificationIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17");
        }

        @Bean
        @ServiceConnection
        KafkaContainer kafka() {
            return new KafkaContainer("apache/kafka:4.1.0");
        }
    }

    @Autowired
    ClaimService claims;

    @Autowired
    KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void approvedClaimIsPublishedAndNotifiedOnceEvenWhenTheEventIsRedelivered() {
        Actor claimant = user(Role.CLAIMANT);
        Actor officer = user(Role.CLAIMS_OFFICER);
        ClaimSnapshot claim = claims.submit(claimant, policy(claimant), LocalDate.now(), "Hail damage on roof");
        claims.pickUp(officer, claim.id(), Money.of("8000", "SGD"));
        claims.approve(officer, claim.id(), Money.of("7500", "SGD"));

        // Outbox rows get published, and the approval produces exactly one notification.
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(unpublished(claim.id())).isZero();
            assertThat(notificationTypes(claimant)).containsExactlyInAnyOrder("CLAIM_SUBMITTED", "CLAIM_APPROVED");
        });

        // Redeliver the approved event (same id, same key), then a marker on the same key. Same key means
        // same partition, so once the marker is processed the duplicate has been processed too.
        String approvedPayload = jdbc.queryForObject("""
                select payload::text from outbox_event where aggregate_id = ? and event_type = 'CLAIM_APPROVED'
                """, String.class, claim.id());
        UUID approvedEventId = UUID.fromString(jdbc.queryForObject("""
                select id::text from outbox_event where aggregate_id = ? and event_type = 'CLAIM_APPROVED'
                """, String.class, claim.id()));
        UUID markerId = UUID.randomUUID();
        String marker = """
                {"eventId":"%s","type":"TEST_MARKER","claimId":"%s","claimantId":"%s"}
                """.formatted(markerId, claim.id(), claimant.id());

        kafkaTemplate.send("claims.events", claim.id().toString(), approvedPayload);
        kafkaTemplate.send("claims.events", claim.id().toString(), marker);

        await().atMost(Duration.ofSeconds(30)).until(() -> processed(markerId));

        assertThat(notificationTypes(claimant)).containsExactlyInAnyOrder("CLAIM_SUBMITTED", "CLAIM_APPROVED");
        assertThat(jdbc.queryForObject("select count(*) from processed_event where event_id = ?", Integer.class,
                approvedEventId)).isEqualTo(1);
    }

    // --- helpers --------------------------------------------------------------------------------

    private int unpublished(UUID claimId) {
        return jdbc.queryForObject(
                "select count(*) from outbox_event where aggregate_id = ? and published_at is null", Integer.class,
                claimId);
    }

    private List<String> notificationTypes(Actor claimant) {
        return jdbc.queryForList("select type from notification where recipient_id = ?", String.class, claimant.id());
    }

    private boolean processed(UUID eventId) {
        return jdbc.queryForObject("select count(*) from processed_event where event_id = ?", Integer.class,
                eventId) == 1;
    }

    private Actor user(Role role) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into app_user (id, username, password_hash, role, market) values (?, ?, 'x', ?, 'SG')",
                id, "user-" + id, role.name());
        return new Actor(id, role);
    }

    private UUID policy(Actor holder) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into policy (id, policy_number, holder_id, market, line, currency)
                values (?, ?, ?, 'SG', 'PROPERTY', 'SGD')
                """, id, "POL-" + id, holder.id());
        return id;
    }
}
