package com.claimsplatform.claims.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/**
 * An amount in one currency. The allowed number of decimals comes from
 * {@link Currency#getDefaultFractionDigits()} (ISO 4217 minor unit); no hard-coded list.
 * The amount is normalised to exactly that scale, and more decimals than that are rejected, never rounded.
 */
public record Money(BigDecimal amount, Currency currency) {

    public Money {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        int digits = currency.getDefaultFractionDigits();
        if (digits < 0) {
            throw new IllegalArgumentException("Currency " + currency + " has no minor unit");
        }
        if (Math.max(amount.stripTrailingZeros().scale(), 0) > digits) {
            throw new IllegalArgumentException(
                    amount.toPlainString() + " has more than " + digits + " decimals allowed for " + currency);
        }
        amount = amount.setScale(digits, RoundingMode.UNNECESSARY);
    }

    public static Money of(String amount, String currencyCode) {
        return new Money(new BigDecimal(amount), Currency.getInstance(currencyCode));
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }
}
