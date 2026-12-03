package com.claimsplatform.claims.notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(UUID id, UUID claimId, String claimNumber, String type, String message,
                               Instant createdAt, Instant readAt) {
}
