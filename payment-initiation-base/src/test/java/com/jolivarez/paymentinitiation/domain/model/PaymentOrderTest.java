package com.jolivarez.paymentinitiation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PaymentOrderTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-01-20T18:00:00Z"), ZoneOffset.UTC);

    @Test
    void initiateShouldPopulateDefaults() {
        var debtor = AccountReference.of("DE44500105175407324931");
        var creditor = AccountReference.of("FR7630006000011234567890189");
        var money = Money.of(new BigDecimal("100.00"), "EUR");
        LocalDate executionDate = LocalDate.of(2026, 1, 25);

        PaymentOrder order = PaymentOrder.initiate(
                "EXT-555",
                debtor,
                creditor,
                money,
                Optional.of("Invoice 555"),
                executionDate,
                FIXED_CLOCK,
                Optional.of("IDEMP-999"));

        assertThat(order.id()).startsWith("PO-");
        assertThat(order.externalReference()).isEqualTo("EXT-555");
        assertThat(order.debtorAccount()).isEqualTo(debtor);
        assertThat(order.creditorAccount()).isEqualTo(creditor);
        assertThat(order.instructedAmount()).isEqualTo(money);
        assertThat(order.remittanceInformationOptional()).contains("Invoice 555");
        assertThat(order.requestedExecutionDate()).isEqualTo(executionDate);
        assertThat(order.status()).isEqualTo(PaymentOrderStatus.RECEIVED);
        assertThat(order.createdAt()).isEqualTo(OffsetDateTime.ofInstant(FIXED_CLOCK.instant(), ZoneOffset.UTC));
        assertThat(order.updatedAt()).isEqualTo(order.createdAt());
        assertThat(order.idempotencyKeyOptional()).contains("IDEMP-999");
    }

    @Test
    void initiateShouldRejectBlankRemittanceOrIdempotency() {
        var debtor = AccountReference.of("DE44500105175407324931");
        var creditor = AccountReference.of("FR7630006000011234567890189");
        var money = Money.of(new BigDecimal("50.00"), "USD");

        PaymentOrder order = PaymentOrder.initiate(
                "EXT-111",
                debtor,
                creditor,
                money,
                Optional.of("   "),
                LocalDate.now(),
                FIXED_CLOCK,
                Optional.of("   "));

        assertThat(order.remittanceInformationOptional()).isEmpty();
        assertThat(order.idempotencyKeyOptional()).isEmpty();
    }

    @Test
    void withStatusShouldUpdateStatusAndTimestamp() {
        var debtor = AccountReference.of("DE44500105175407324931");
        var creditor = AccountReference.of("FR7630006000011234567890189");
        var money = Money.of(new BigDecimal("120.00"), "GBP");
        OffsetDateTime created = OffsetDateTime.parse("2026-01-20T10:00:00Z");
        OffsetDateTime updated = OffsetDateTime.parse("2026-01-20T11:00:00Z");
        PaymentOrder order = PaymentOrder.restore(
                "PO-123",
                "EXT-777",
                debtor,
                creditor,
                money,
                null,
                LocalDate.of(2026, 1, 23),
                PaymentOrderStatus.RECEIVED,
                created,
                updated,
                null);

        Clock updateClock = Clock.fixed(Instant.parse("2026-01-20T12:15:30Z"), ZoneOffset.UTC);
        PaymentOrder progressed = order.withStatus(PaymentOrderStatus.INITIATED, updateClock);

        assertThat(progressed.status()).isEqualTo(PaymentOrderStatus.INITIATED);
        assertThat(progressed.createdAt()).isEqualTo(created);
        assertThat(progressed.updatedAt()).isEqualTo(OffsetDateTime.ofInstant(updateClock.instant(), ZoneOffset.UTC));
        assertThat(progressed.id()).isEqualTo(order.id());
    }

    @Test
    void shouldRejectNullId() {
        assertThatThrownBy(() -> PaymentOrder.restore(
                null,
                "EXT",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("10.00"), "EUR"),
                null,
                LocalDate.now(),
                PaymentOrderStatus.RECEIVED,
                OffsetDateTime.now(),
                OffsetDateTime.now(),
                null)).isInstanceOf(NullPointerException.class);
    }
}
