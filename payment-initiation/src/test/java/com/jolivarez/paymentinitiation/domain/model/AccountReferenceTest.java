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
    void shouldRejectBlankIban() {
        assertThatThrownBy(() -> AccountReference.of("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("IBAN must not be blank");
    }

    @Test
    void equalsAndHashCodeUseNormalizedIban() {
        AccountReference reference = AccountReference.of("DE12500105170648489890");
        AccountReference same = AccountReference.of("DE12500105170648489890");

        assertThat(reference)
                .isEqualTo(reference)
                .isEqualTo(same)
                .hasSameHashCodeAs(same)
                .isNotEqualTo(AccountReference.of("DE44500105175407324931"));
        assertThat(reference.equals("not-account")).isFalse();
    }
}
