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
    void shouldNormalizeUsingCurrencyFractionDigits() {
        Money money = Money.of(new BigDecimal("12.3456"), "JPY");

        assertThat(money.amount()).isEqualTo(new BigDecimal("12"));
        assertThat(money.currency()).isEqualTo("JPY");
    }

    @Test
    void equalsAndHashCodeRespectAmountAndCurrency() {
        Money eur = Money.of(new BigDecimal("10.00"), "EUR");
        Money eurSame = Money.of(new BigDecimal("10"), "eur");
        Money usd = Money.of(new BigDecimal("10.00"), "USD");

        assertThat(eur)
                .isEqualTo(eur)
                .isEqualTo(eurSame)
                .hasSameHashCodeAs(eurSame)
                .isNotEqualTo(usd)
                .isNotEqualTo("money");
    }
}
