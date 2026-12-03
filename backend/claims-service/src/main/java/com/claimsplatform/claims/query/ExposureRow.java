package com.claimsplatform.claims.query;

import java.math.BigDecimal;

/** Outstanding reserve per market and currency. Currencies are never added together (no FX). */
public record ExposureRow(String market, String currency, long claimsWithReserve, BigDecimal outstandingReserve) {
}
