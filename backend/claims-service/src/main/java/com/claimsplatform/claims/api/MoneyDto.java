package com.claimsplatform.claims.api;

import java.math.BigDecimal;

import com.claimsplatform.claims.claim.ClaimRuleViolationException;
import com.claimsplatform.claims.common.Money;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record MoneyDto(@NotNull @Positive BigDecimal amount, @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {

    /** Unknown currency or too many decimals become a 400, not a 500. */
    Money toMoney() {
        try {
            return Money.of(amount.toPlainString(), currency);
        } catch (IllegalArgumentException e) {
            throw new ClaimRuleViolationException(e.getMessage());
        }
    }
}
