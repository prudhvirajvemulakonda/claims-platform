package com.claimsplatform.claims.query;

import java.util.UUID;

public record PolicyView(UUID id, String policyNumber, String line, String market, String currency) {
}
