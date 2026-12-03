package com.claimsplatform.claims.outbox;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saves an event to the outbox table. MANDATORY propagation: it must join the caller's transaction,
 * so the event is committed together with the state change, or not at all. Never talks to Kafka.
 */
@Component
public class OutboxWriter {

    private final EntityManager entityManager;
    private final JsonMapper jsonMapper;

    public OutboxWriter(EntityManager entityManager, JsonMapper jsonMapper) {
        this.entityManager = entityManager;
        this.jsonMapper = jsonMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void write(UUID eventId, String aggregateType, UUID aggregateId, String eventType, Object payload,
                      Instant createdAt) {
        String json = jsonMapper.writeValueAsString(payload);
        entityManager.persist(new OutboxEvent(eventId, aggregateType, aggregateId, eventType, json, createdAt));
    }
}
