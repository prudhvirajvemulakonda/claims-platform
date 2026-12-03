package com.claimsplatform.claims.query;

import java.util.UUID;

/**
 * Open claims (UNDER_REVIEW, INFO_REQUESTED, APPROVED) per officer. Age is days since submitted_at;
 * waiting on claimant = INFO_REQUESTED, with the longest wait in days since status_changed_at.
 */
public record WorkloadRow(UUID officerId, String officer, long openClaims, long age0To7Days, long age8To30Days,
                          long age31PlusDays, long waitingOnClaimant, long maxDaysWaitingOnClaimant) {
}
