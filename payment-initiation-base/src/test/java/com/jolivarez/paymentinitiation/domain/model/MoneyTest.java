package com.jolivarez.paymentinitiation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void shouldNormalizeScaleUsingCurrencyFractionDigits() {
        Money money = Money.of(new BigDecimal("12.345"), "eur");

        assertThat(money.amount()).isEqualTo(new BigDecimal("12.35"));
        assertThat(money.currency()).isEqualTo("EUR");
    }

    @Test
    void shouldRejectZeroOrNegativeAmount() {
        assertThatThrownBy(() -> Money.of(BigDecimal.ZERO, "USD"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("greater than zero");
    }

    @Test
    void shouldRejectUnknownCurrency() {
        assertThatThrownBy(() -> Money.of(new BigDecimal("10.00"), "XYZ"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNormalizeToCurrencyCaseInsensitive() {
        Money money = Money.of(new BigDecimal("25.00"), "usd");

        assertThat(money.currency()).isEqualTo("USD");
    }

    @Test
    void equalityShouldIgnoreScaleDifferences() {
        Money first = Money.of(new BigDecimal("5"), "EUR");
        Money second = Money.of(new BigDecimal("5.00"), "EUR");

        assertThat(first)
                .isEqualTo(second)
                .hasSameHashCodeAs(second);
    }
}
