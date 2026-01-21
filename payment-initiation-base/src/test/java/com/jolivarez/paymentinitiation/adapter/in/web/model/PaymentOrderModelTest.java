package com.jolivarez.paymentinitiation.adapter.in.web.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

class PaymentOrderModelTest {

    @Test
    void builderShouldPopulateAllFields() {
        AccountReference debtor = new AccountReference().iban("DE44500105175407324931");
        AccountReference creditor = new AccountReference().iban("FR7630006000011234567890189");
        Money money = new Money().amount(new java.math.BigDecimal("10.50")).currency("EUR");
        LocalDate executionDate = LocalDate.of(2026, 1, 21);

        PaymentOrder model = new PaymentOrder()
                .id("PO-1")
                .externalReference("EXT-1")
                .debtorAccount(debtor)
                .creditorAccount(creditor)
                .instructedAmount(money)
                .remittanceInformation("Invoice 123")
                .requestedExecutionDate(executionDate)
                .status("INITIATED");

        assertThat(model.getId()).isEqualTo("PO-1");
        assertThat(model.getExternalReference()).isEqualTo("EXT-1");
        assertThat(model.getDebtorAccount()).isEqualTo(debtor);
        assertThat(model.getCreditorAccount()).isEqualTo(creditor);
        assertThat(model.getInstructedAmount()).isEqualTo(money);
        assertThat(model.getRequestedExecutionDate()).isEqualTo(executionDate);
        JsonNullable<String> remittance = model.getRemittanceInformation();
        assertThat(remittance.isPresent()).isTrue();
        assertThat(remittance.orElse(null)).isEqualTo("Invoice 123");
        assertThat(model.getStatus()).isEqualTo("INITIATED");
        assertThat(model.toString()).contains("PaymentOrder");
    }

    @Test
    void equalsAndHashCodeReflectJsonNullableState() {
        AccountReference debtor = new AccountReference("DE44500105175407324931");
        AccountReference creditor = new AccountReference("FR7630006000011234567890189");
        Money money = new Money(new java.math.BigDecimal("10.50"), "EUR");
        LocalDate executionDate = LocalDate.of(2026, 1, 21);

        PaymentOrder base = new PaymentOrder("PO-1", "EXT-1", debtor, creditor, money, executionDate, "INITIATED");
        base.setRemittanceInformation(JsonNullable.of("Invoice 123"));

        PaymentOrder same = new PaymentOrder("PO-1", "EXT-1", debtor, creditor, money, executionDate, "INITIATED");
        same.setRemittanceInformation(JsonNullable.of("Invoice 123"));

        PaymentOrder different = new PaymentOrder("PO-1", "EXT-1", debtor, creditor, money, executionDate, "INITIATED");
        different.setRemittanceInformation(JsonNullable.undefined());

        assertThat(base)
                .isEqualTo(same)
                .hasSameHashCodeAs(same);
        assertThat(base).isNotEqualTo(different);
    }
}
