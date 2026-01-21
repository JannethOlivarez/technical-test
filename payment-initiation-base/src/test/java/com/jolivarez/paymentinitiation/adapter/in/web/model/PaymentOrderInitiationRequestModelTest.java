package com.jolivarez.paymentinitiation.adapter.in.web.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

class PaymentOrderInitiationRequestModelTest {

    @Test
    void fluentBuilderShouldPopulateAllFields() {
        AccountReference debtor = new AccountReference().iban("DE44500105175407324931");
        AccountReference creditor = new AccountReference().iban("FR7630006000011234567890189");
        Money money = new Money().amount(new java.math.BigDecimal("10.50")).currency("EUR");
        LocalDate executionDate = LocalDate.of(2026, 1, 21);

        PaymentOrderInitiationRequest request = new PaymentOrderInitiationRequest()
                .externalReference("EXT-001")
                .debtorAccount(debtor)
                .creditorAccount(creditor)
                .instructedAmount(money)
                .remittanceInformation("Invoice 123")
                .requestedExecutionDate(executionDate);

        assertThat(request.getExternalReference()).isEqualTo("EXT-001");
        assertThat(request.getDebtorAccount()).isEqualTo(debtor);
        assertThat(request.getCreditorAccount()).isEqualTo(creditor);
        assertThat(request.getInstructedAmount()).isEqualTo(money);
        assertThat(request.getRequestedExecutionDate()).isEqualTo(executionDate);
        JsonNullable<String> remittance = request.getRemittanceInformation();
        assertThat(remittance.isPresent()).isTrue();
        assertThat(remittance.orElse(null)).isEqualTo("Invoice 123");
    }

    @Test
    void equalsAndHashCodeConsiderJsonNullable() {
        AccountReference debtor = new AccountReference("DE44500105175407324931");
        AccountReference creditor = new AccountReference("FR7630006000011234567890189");
        Money money = new Money(new java.math.BigDecimal("10.50"), "EUR");
        LocalDate executionDate = LocalDate.of(2026, 1, 21);

        PaymentOrderInitiationRequest baseline = new PaymentOrderInitiationRequest(
                "EXT-001", debtor, creditor, money, executionDate);
        baseline.setRemittanceInformation(JsonNullable.of("Invoice 123"));

        PaymentOrderInitiationRequest same = new PaymentOrderInitiationRequest(
                "EXT-001", debtor, creditor, money, executionDate);
        same.setRemittanceInformation(JsonNullable.of("Invoice 123"));

        PaymentOrderInitiationRequest different = new PaymentOrderInitiationRequest(
                "EXT-001", debtor, creditor, money, executionDate);
        different.setRemittanceInformation(JsonNullable.undefined());

        assertThat(baseline)
                .isEqualTo(same)
                .hasSameHashCodeAs(same);
        assertThat(baseline).isNotEqualTo(different);
    }
}
