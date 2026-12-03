package com.claimsplatform.claims.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void normalisesToCurrencyScale() {
        assertThat(Money.of("100", "SGD").amount()).isEqualTo(new BigDecimal("100.00"));
        assertThat(Money.of("100.5", "AUD").amount()).isEqualTo(new BigDecimal("100.50"));
    }

    @Test
    void idrAllowsTwoDecimalsPerIso4217() {
        assertThat(Money.of("150000.50", "IDR").amount()).isEqualTo(new BigDecimal("150000.50"));
    }

    @Test
    void rejectsMoreDecimalsThanTheCurrencyAllows() {
        assertThatThrownBy(() -> Money.of("10.005", "SGD")).isInstanceOf(IllegalArgumentException.class);
        // JPY has 0 minor digits in ISO 4217: shows the rule comes from java.util.Currency, not a list.
        assertThatThrownBy(() -> Money.of("10.5", "JPY")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void trailingZerosBeyondScaleAreNotExtraDecimals() {
        assertThat(Money.of("10.500", "HKD").amount()).isEqualTo(new BigDecimal("10.50"));
        assertThat(Money.of("10.00", "JPY").amount()).isEqualTo(new BigDecimal("10"));
    }
}
