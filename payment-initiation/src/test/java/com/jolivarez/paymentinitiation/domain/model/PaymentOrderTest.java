package com.jolivarez.paymentinitiation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PaymentOrderTest {

    private static final AccountReference DEBTOR = AccountReference.of("DE44500105175407324931");
    private static final AccountReference CREDITOR = AccountReference.of("FR1420041010050500013M02606");
    private static final Money AMOUNT = Money.of(new BigDecimal("125.25"), "EUR");
    private static final LocalDate REQUESTED_DATE = LocalDate.of(2024, 2, 2);
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2024-02-02T10:15:30Z"), ZoneOffset.UTC);

    @Test
    void initiatePopulatesDefaultFields() {
        PaymentOrder paymentOrder = PaymentOrder.initiate(
                "EXT-123",
                DEBTOR,
                CREDITOR,
                AMOUNT,
                Optional.of("Invoice payment"),
                REQUESTED_DATE,
                FIXED_CLOCK,
                Optional.of("IDEMP-123"));

        assertThat(paymentOrder.id()).startsWith("PO-");
        assertThat(paymentOrder.externalReference()).isEqualTo("EXT-123");
        assertThat(paymentOrder.debtorAccount()).isEqualTo(DEBTOR);
        assertThat(paymentOrder.creditorAccount()).isEqualTo(CREDITOR);
        assertThat(paymentOrder.instructedAmount()).isEqualTo(AMOUNT);
        assertThat(paymentOrder.remittanceInformation()).isEqualTo("Invoice payment");
        assertThat(paymentOrder.requestedExecutionDate()).isEqualTo(REQUESTED_DATE);
        assertThat(paymentOrder.status()).isEqualTo(PaymentOrderStatus.RECEIVED);
        assertThat(paymentOrder.createdAt()).isEqualTo(Instant.parse("2024-02-02T10:15:30Z").atOffset(ZoneOffset.UTC));
        assertThat(paymentOrder.updatedAt()).isEqualTo(Instant.parse("2024-02-02T10:15:30Z").atOffset(ZoneOffset.UTC));
        assertThat(paymentOrder.idempotencyKey()).isEqualTo("IDEMP-123");
    }

    @Test
    void initiateDropsBlankOptionalValues() {
        PaymentOrder paymentOrder = PaymentOrder.initiate(
                "EXT-123",
                DEBTOR,
                CREDITOR,
                AMOUNT,
                Optional.of("   \t   "),
                REQUESTED_DATE,
                FIXED_CLOCK,
                Optional.of("   " ));

        assertThat(paymentOrder.remittanceInformation()).isNull();
        assertThat(paymentOrder.idempotencyKey()).isNull();
    }

    @Test
    void initiateRejectsNullIdempotencyOptional() {
        assertThatThrownBy(() -> PaymentOrder.initiate(
                "EXT-123",
                DEBTOR,
                CREDITOR,
                AMOUNT,
                Optional.empty(),
                REQUESTED_DATE,
                FIXED_CLOCK,
                null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("idempotencyKey");
    }

    @Test
    void restoreRejectsBlankRemittance() {
        assertThatThrownBy(() -> PaymentOrder.restore(
                "PO-123",
                "EXT-123",
                DEBTOR,
                CREDITOR,
                AMOUNT,
                "   ",
                REQUESTED_DATE,
                PaymentOrderStatus.RECEIVED,
                Instant.parse("2024-02-02T10:15:30Z").atOffset(ZoneOffset.UTC),
                Instant.parse("2024-02-02T12:15:30Z").atOffset(ZoneOffset.UTC),
                "IDEMP-123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("remittanceInformation");
    }

    @Test
    void withStatusUpdatesStatusAndTimestamp() {
        PaymentOrder paymentOrder = PaymentOrder.restore(
                "PO-123",
                "EXT-123",
                DEBTOR,
                CREDITOR,
                AMOUNT,
                "Invoice payment",
                REQUESTED_DATE,
                PaymentOrderStatus.RECEIVED,
                Instant.parse("2024-02-02T10:15:30Z").atOffset(ZoneOffset.UTC),
                Instant.parse("2024-02-02T10:15:30Z").atOffset(ZoneOffset.UTC),
                "IDEMP-123");

        Clock laterClock = Clock.fixed(Instant.parse("2024-02-02T11:00:00Z"), ZoneOffset.UTC);
        PaymentOrder updated = paymentOrder.withStatus(PaymentOrderStatus.VALIDATED, laterClock);

        assertThat(updated.status()).isEqualTo(PaymentOrderStatus.VALIDATED);
        assertThat(updated.updatedAt()).isEqualTo(Instant.parse("2024-02-02T11:00:00Z").atOffset(ZoneOffset.UTC));
        assertThat(updated.createdAt()).isEqualTo(paymentOrder.createdAt());
        assertThat(updated.id()).isEqualTo(paymentOrder.id());
    }
}
