package com.jolivarez.paymentinitiation.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jolivarez.paymentinitiation.adapter.in.web.model.AccountReference;
import com.jolivarez.paymentinitiation.adapter.in.web.model.Money;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderInitiationRequest;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService.InitiationResult;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class PaymentOrderMapperTest {

    private final PaymentOrderMapper mapper = new PaymentOrderMapper();

    @Test
    void toCommandMapsFieldsAndTrimsHeaders() {
        PaymentOrderInitiationRequest request = new PaymentOrderInitiationRequest()
                .externalReference("EXT-999")
                .debtorAccount(new AccountReference().iban("DE44500105175407324931"))
                .creditorAccount(new AccountReference().iban("FR7630006000011234567890189"))
                .instructedAmount(new Money(new BigDecimal("120.50"), "EUR"))
                .remittanceInformation("  Optional note  ")
                .requestedExecutionDate(LocalDate.of(2026, 2, 1));

        var command = mapper.toCommand(request, "  IDEMP-KEY  ");

        assertThat(command.externalReference()).isEqualTo("EXT-999");
        assertThat(command.debtorAccount().iban()).isEqualTo("DE44500105175407324931");
        assertThat(command.creditorAccount().iban()).isEqualTo("FR7630006000011234567890189");
        assertThat(command.instructedAmount().amount()).isEqualByComparingTo("120.50");
        assertThat(command.instructedAmount().currency()).isEqualTo("EUR");
        assertThat(command.remittanceInformation()).contains("Optional note");
        assertThat(command.idempotencyKey()).contains("IDEMP-KEY");
        assertThat(command.requestedExecutionDate()).isEqualTo(LocalDate.of(2026, 2, 1));
    }

    @Test
    void toResponseMapsDomainToTransport() {
        PaymentOrder order = PaymentOrder.restore(
                "PO-1",
                "EXT-1",
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of("DE44500105175407324931"),
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of("FR7630006000011234567890189"),
                com.jolivarez.paymentinitiation.domain.model.Money.of(new BigDecimal("10.00"), "EUR"),
                "Invoice",
                LocalDate.of(2026, 1, 22),
                PaymentOrderStatus.INITIATED,
                OffsetDateTime.parse("2026-01-20T20:00:00Z"),
                OffsetDateTime.parse("2026-01-20T21:00:00Z"),
                null);

        var response = mapper.toResponse(order);

        assertThat(response.getId()).isEqualTo("PO-1");
        assertThat(response.getDebtorAccount().getIban()).isEqualTo("DE44500105175407324931");
        assertThat(response.getInstructedAmount().getAmount()).isEqualByComparingTo("10.00");
        assertThat(response.getStatus()).isEqualTo("INITIATED");
        assertThat(response.getRemittanceInformation()).isNotNull();
        assertThat(response.getRemittanceInformation().isPresent()).isTrue();
        assertThat(response.getRemittanceInformation().get()).isEqualTo("Invoice");
    }

    @Test
    void buildLocationAppendsPaymentOrderId() {
        PaymentOrder order = PaymentOrder.restore(
                "PO-879",
                "EXT-5",
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of("DE44500105175407324931"),
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of("FR7630006000011234567890189"),
                com.jolivarez.paymentinitiation.domain.model.Money.of(new BigDecimal("20.00"), "EUR"),
                null,
                LocalDate.of(2026, 3, 10),
                PaymentOrderStatus.RECEIVED,
                OffsetDateTime.now(),
                OffsetDateTime.now(),
                "IDEMP");

        var location = mapper.buildLocation(new InitiationResult(order, true), URI.create("http://host/payment-initiation/payment-orders"));

        assertThat(location.toString()).isEqualTo("http://host/payment-initiation/payment-orders/PO-879");
    }
}
