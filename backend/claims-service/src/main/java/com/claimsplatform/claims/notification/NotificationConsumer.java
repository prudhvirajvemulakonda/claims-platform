package com.claimsplatform.claims.notification;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Lives in claims-service for now but talks to the rest only through Kafka (ADR-003).
 * Acks the record only after the notification transaction has committed.
 */
@Component
public class NotificationConsumer {

    private final NotificationService notifications;
    private final JsonMapper jsonMapper;

    public NotificationConsumer(NotificationService notifications, JsonMapper jsonMapper) {
        this.notifications = notifications;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "${app.kafka.claims-events-topic}", groupId = NotificationService.CONSUMER,
            autoStartup = "${app.notifications.consumer.enabled}")
    public void onClaimEvent(ConsumerRecord<String, String> record, Acknowledgment ack) {
        ClaimEventMessage event = jsonMapper.readValue(record.value(), ClaimEventMessage.class);
        notifications.handle(event);
        ack.acknowledge();
    }
}
