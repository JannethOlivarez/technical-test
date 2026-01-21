package com.jolivarez.paymentinitiation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AccountReferenceTest {

    @Test
    void shouldCreateAccountReferenceWhenIbanIsValid() {
        AccountReference reference = AccountReference.of("DE12500105170648489890");

        assertThat(reference.iban()).isEqualTo("DE12500105170648489890");
    }

    @Test
    void shouldRejectInvalidIban() {
        assertThatThrownBy(() -> AccountReference.of("invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("IBAN format is invalid");
    }

    @Test
    void shouldTrimWhitespaceAroundIban() {
        AccountReference reference = AccountReference.of("  DE44500105175407324931 \n");

        assertThat(reference.iban()).isEqualTo("DE44500105175407324931");
    }

    @Test
    void shouldRejectBlankIban() {
        assertThatThrownBy(() -> AccountReference.of("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    void shouldRejectLowercaseIban() {
        assertThatThrownBy(() -> AccountReference.of("de44500105175407324931"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("format is invalid");
    }

    @Test
    void shouldImplementEqualityBasedOnIban() {
        AccountReference first = AccountReference.of("DE44500105175407324931");
        AccountReference second = AccountReference.of("DE44500105175407324931");

        assertThat(first)
                .isEqualTo(second)
                .hasSameHashCodeAs(second);
    }
}
