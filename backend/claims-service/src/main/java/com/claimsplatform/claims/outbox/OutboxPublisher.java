package com.claimsplatform.claims.outbox;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Publishes outbox rows to Kafka in seq order. Single instance (ADR-003).
 * No DB transaction is open while talking to Kafka: read a batch, send, wait for the acks in order,
 * and mark each row published only after its ack. On the first failure it stops; that row and the rest
 * are retried on the next tick. A crash between ack and update re-sends the event (at-least-once);
 * consumers de-duplicate on the event id.
 */
@Component
@ConditionalOnProperty(name = "app.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private record PendingEvent(UUID id, UUID aggregateId, String eventType, String payload) {
    }

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final String topic;
    private final int batchSize;
    private final long sendTimeoutMs;

    public OutboxPublisher(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                           @Value("${app.kafka.claims-events-topic}") String topic,
                           @Value("${app.outbox.publisher.batch-size}") int batchSize,
                           @Value("${app.outbox.publisher.send-timeout-ms}") long sendTimeoutMs) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.topic = topic;
        this.batchSize = batchSize;
        this.sendTimeoutMs = sendTimeoutMs;
    }

    @Scheduled(fixedDelayString = "${app.outbox.publisher.poll-interval-ms}")
    public void publishPending() {
        List<PendingEvent> batch = jdbc.query("""
                select id, aggregate_id, event_type, payload::text as payload
                from outbox_event
                where published_at is null
                order by seq
                limit ?
                """, (rs, i) -> new PendingEvent(rs.getObject("id", UUID.class), rs.getObject("aggregate_id", UUID.class),
                rs.getString("event_type"), rs.getString("payload")), batchSize);
        if (batch.isEmpty()) {
            return;
        }

        List<CompletableFuture<SendResult<String, String>>> acks = batch.stream().map(this::send).toList();

        for (int i = 0; i < batch.size(); i++) {
            PendingEvent event = batch.get(i);
            try {
                acks.get(i).get(sendTimeoutMs, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("Publishing outbox event {} failed; it and later events retry next tick", event.id(), e);
                return;
            }
            jdbc.update("update outbox_event set published_at = now() where id = ?", event.id());
        }
    }

    private CompletableFuture<SendResult<String, String>> send(PendingEvent event) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(topic, event.aggregateId().toString(), event.payload());
        record.headers().add("eventId", event.id().toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("eventType", event.eventType().getBytes(StandardCharsets.UTF_8));
        return kafka.send(record);
    }
}
