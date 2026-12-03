package com.claimsplatform.claims.notification;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Turns claim events into claimant notifications. Idempotent: each event id is handled once. */
@Service
public class NotificationService {

    static final String CONSUMER = "claims-notifications";

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final JdbcTemplate jdbc;

    public NotificationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void handle(ClaimEventMessage event) {
        int firstTime = jdbc.update(
                "insert into processed_event (event_id, consumer) values (?, ?) on conflict do nothing",
                event.eventId(), CONSUMER);
        if (firstTime == 0) {
            log.info("Skipping duplicate event {}", event.eventId());
            return;
        }
        // source_event_id is unique too: a second guard if processed_event were ever cleaned up.
        messageFor(event).ifPresent(message -> jdbc.update("""
                insert into notification (id, recipient_id, claim_id, type, message, source_event_id)
                values (?, ?, ?, ?, ?, ?)
                on conflict (source_event_id) do nothing
                """, UUID.randomUUID(), event.claimantId(), event.claimId(), event.type(), message, event.eventId()));
    }

    /** Only these events notify the claimant; others are just marked processed. */
    private static Optional<String> messageFor(ClaimEventMessage e) {
        String claim = e.claimNumber();
        return Optional.ofNullable(switch (e.type()) {
            case "CLAIM_SUBMITTED" -> "We received your claim " + claim + ".";
            case "INFO_REQUESTED" -> "We need more information for claim " + claim + ": " + e.detail();
            case "CLAIM_APPROVED" -> "Your claim " + claim + " has been approved.";
            case "CLAIM_DECLINED" -> "Your claim " + claim + " has been declined: " + e.detail();
            case "CLAIM_CLOSED" -> "Claim " + claim + " is closed. The settlement has been paid.";
            default -> null;
        });
    }
}
