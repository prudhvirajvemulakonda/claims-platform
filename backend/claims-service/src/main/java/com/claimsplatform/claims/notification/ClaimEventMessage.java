package com.claimsplatform.claims.notification;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The fields of a claims.events message this consumer needs. Deliberately not the producer's class. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClaimEventMessage(UUID eventId, String type, UUID claimId, String claimNumber, UUID claimantId,
                                String detail) {
}
