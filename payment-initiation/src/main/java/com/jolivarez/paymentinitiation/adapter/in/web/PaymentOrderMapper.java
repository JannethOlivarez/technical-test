package com.jolivarez.paymentinitiation.adapter.in.web;

import com.jolivarez.paymentinitiation.adapter.in.web.model.AccountReference;
import com.jolivarez.paymentinitiation.adapter.in.web.model.Money;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderInitiationRequest;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderStatusEnum;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService.InitiatePaymentOrderCommand;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService.InitiationResult;
import java.net.URI;
import java.util.Optional;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Bridges OpenAPI-generated transport models with the domain commands and aggregates so the
 * WebFlux adapter remains a thin translation layer within the hexagonal architecture.
 */
@Component
public class PaymentOrderMapper {

    public InitiatePaymentOrderCommand toCommand(PaymentOrderInitiationRequest request, String idempotencyKey) {
        var debtor = com.jolivarez.paymentinitiation.domain.model.AccountReference.of(
                request.getDebtorAccount().getIban());
        var creditor = com.jolivarez.paymentinitiation.domain.model.AccountReference.of(
                request.getCreditorAccount().getIban());
        var amount = com.jolivarez.paymentinitiation.domain.model.Money.of(
                request.getInstructedAmount().getAmount(),
                request.getInstructedAmount().getCurrency());
        JsonNullable<String> remittanceNullable = request.getRemittanceInformation();
        Optional<String> remittance = Optional.ofNullable(remittanceNullable)
                .filter(JsonNullable::isPresent)
                .map(JsonNullable::get)
                .map(String::trim)
                .filter(value -> !value.isBlank());
        Optional<String> idempotency = Optional.ofNullable(idempotencyKey)
                .map(String::trim)
                .filter(value -> !value.isBlank());
        return new InitiatePaymentOrderCommand(
                request.getExternalReference(),
                debtor,
                creditor,
                amount,
                remittance,
                request.getRequestedExecutionDate(),
                idempotency
        );
    }

    public com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrder toResponse(PaymentOrder paymentOrder) {
        var response = new com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrder()
                .id(paymentOrder.id())
                .externalReference(paymentOrder.externalReference())
                .debtorAccount(toAccountReference(paymentOrder.debtorAccount().iban()))
                .creditorAccount(toAccountReference(paymentOrder.creditorAccount().iban()))
                .instructedAmount(toMoney(paymentOrder.instructedAmount().amount(), paymentOrder.instructedAmount().currency()))
                .requestedExecutionDate(paymentOrder.requestedExecutionDate())
                .status(PaymentOrderStatusEnum.fromValue(paymentOrder.status().name()))
                .createdAt(paymentOrder.createdAt())
                .updatedAt(paymentOrder.updatedAt());
        paymentOrder.remittanceInformationOptional()
                .ifPresent(response::remittanceInformation);
        return response;
    }

    public com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderStatus toStatusResponse(PaymentOrder paymentOrder) {
        return new com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderStatus()
                .id(paymentOrder.id())
                .status(PaymentOrderStatusEnum.fromValue(paymentOrder.status().name()))
                .lastUpdate(paymentOrder.updatedAt());
    }

    public URI buildLocation(InitiationResult initiationResult, URI requestUri) {
        return UriComponentsBuilder.fromUri(requestUri)
                .replaceQuery(null)
                .pathSegment(initiationResult.paymentOrder().id())
                .build()
                .toUri();
    }

    private AccountReference toAccountReference(String iban) {
        return new AccountReference().iban(iban);
    }

    private Money toMoney(java.math.BigDecimal amount, String currency) {
        return new Money(amount, currency);
    }
}
