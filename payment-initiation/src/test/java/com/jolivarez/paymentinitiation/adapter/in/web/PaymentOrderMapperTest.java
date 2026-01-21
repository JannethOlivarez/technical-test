package com.jolivarez.paymentinitiation.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jolivarez.paymentinitiation.adapter.in.web.model.AccountReference;
import com.jolivarez.paymentinitiation.adapter.in.web.model.Money;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderInitiationRequest;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderStatusEnum;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;

class PaymentOrderMapperTest {

    private static final String DEBTOR_IBAN = "DE44500105175407324931";
    private static final String CREDITOR_IBAN = "FR1420041010050500013M02606";
    private static final LocalDate REQUESTED_DATE = LocalDate.of(2024, 3, 10);
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.of(2024, 3, 10, 12, 15, 30, 0, ZoneOffset.UTC);
    private static final OffsetDateTime UPDATED_AT = CREATED_AT.plusHours(4);

    private final PaymentOrderMapper mapper = new PaymentOrderMapper();

    @Test
    void toCommandMapsFieldsAndTrimsValues() {
        PaymentOrderInitiationRequest request = baseRequest();
        request.remittanceInformation("   Invoice 42   ");
        String idempotencyKey = "  IDEMP-42  ";

        PaymentOrderCommandService.InitiatePaymentOrderCommand command = mapper.toCommand(request, idempotencyKey);

        assertThat(command.externalReference()).isEqualTo("EXT-123");
        assertThat(command.debtorAccount().iban()).isEqualTo(DEBTOR_IBAN);
        assertThat(command.creditorAccount().iban()).isEqualTo(CREDITOR_IBAN);
        assertThat(command.instructedAmount().amount()).isEqualTo(new BigDecimal("125.50"));
        assertThat(command.instructedAmount().currency()).isEqualTo("EUR");
        assertThat(command.remittanceInformation()).contains("Invoice 42");
        assertThat(command.requestedExecutionDate()).isEqualTo(REQUESTED_DATE);
        assertThat(command.idempotencyKey()).contains("IDEMP-42");
    }

    @Test
    void toCommandDropsBlankOptionalValues() {
        PaymentOrderInitiationRequest request = baseRequest();
        request.setRemittanceInformation(JsonNullable.of("   \t  "));

        PaymentOrderCommandService.InitiatePaymentOrderCommand command = mapper.toCommand(request, "   ");

        assertThat(command.remittanceInformation()).isEmpty();
        assertThat(command.idempotencyKey()).isEmpty();
    }

    @Test
    void toResponseMapsDomainAggregate() {
        PaymentOrder paymentOrder = paymentOrder(Optional.of("Invoice 42"));

        com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrder response = mapper.toResponse(paymentOrder);

        assertThat(response.getId()).isEqualTo(paymentOrder.id());
        assertThat(response.getExternalReference()).isEqualTo(paymentOrder.externalReference());
        assertThat(response.getDebtorAccount().getIban()).isEqualTo(DEBTOR_IBAN);
        assertThat(response.getCreditorAccount().getIban()).isEqualTo(CREDITOR_IBAN);
        assertThat(response.getInstructedAmount().getAmount()).isEqualTo(new BigDecimal("125.50"));
        assertThat(response.getInstructedAmount().getCurrency()).isEqualTo("EUR");
        assertThat(response.getStatus()).isEqualTo(PaymentOrderStatusEnum.RECEIVED);
        assertThat(response.getRemittanceInformation()).isEqualTo(JsonNullable.of("Invoice 42"));
        assertThat(response.getCreatedAt()).isEqualTo(CREATED_AT);
        assertThat(response.getUpdatedAt()).isEqualTo(UPDATED_AT);
    }

    @Test
    void toStatusResponseMapsDomainAggregate() {
        PaymentOrder paymentOrder = paymentOrder(Optional.empty());

        var statusResponse = mapper.toStatusResponse(paymentOrder);

        assertThat(statusResponse.getId()).isEqualTo(paymentOrder.id());
        assertThat(statusResponse.getStatus()).isEqualTo(PaymentOrderStatusEnum.RECEIVED);
        assertThat(statusResponse.getLastUpdate()).isEqualTo(UPDATED_AT);
    }

    @Test
    void buildLocationAppendsPaymentOrderId() {
        PaymentOrder paymentOrder = paymentOrder(Optional.empty());
        PaymentOrderCommandService.InitiationResult result = new PaymentOrderCommandService.InitiationResult(paymentOrder, true);

        URI location = mapper.buildLocation(result, URI.create("https://api.test/payment-initiation/payment-orders"));

        assertThat(location).hasToString("https://api.test/payment-initiation/payment-orders/PO-999");
    }

    private PaymentOrderInitiationRequest baseRequest() {
        return new PaymentOrderInitiationRequest()
                .externalReference("EXT-123")
                .debtorAccount(new AccountReference().iban(DEBTOR_IBAN))
                .creditorAccount(new AccountReference().iban(CREDITOR_IBAN))
                .instructedAmount(new Money(new BigDecimal("125.50"), "EUR"))
                .remittanceInformation("Invoice 42")
                .requestedExecutionDate(REQUESTED_DATE);
    }

    private PaymentOrder paymentOrder(Optional<String> remittance) {
        return PaymentOrder.restore(
                "PO-999",
                "EXT-123",
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of(DEBTOR_IBAN),
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of(CREDITOR_IBAN),
                com.jolivarez.paymentinitiation.domain.model.Money.of(new BigDecimal("125.50"), "EUR"),
                remittance.orElse(null),
                REQUESTED_DATE,
                PaymentOrderStatus.RECEIVED,
                CREATED_AT,
                UPDATED_AT,
                "IDEMP-42"
        );
    }
}
