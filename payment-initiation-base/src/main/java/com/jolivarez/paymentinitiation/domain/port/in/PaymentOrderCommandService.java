package com.jolivarez.paymentinitiation.domain.port.in;

import com.jolivarez.paymentinitiation.domain.model.AccountReference;
import com.jolivarez.paymentinitiation.domain.model.Money;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;

import java.time.LocalDate;
import java.util.Optional;
import reactor.core.publisher.Mono;

public interface PaymentOrderCommandService {

    Mono<InitiationResult> initiate(InitiatePaymentOrderCommand command);

    record InitiatePaymentOrderCommand(
            String externalReference,
            AccountReference debtorAccount,
            AccountReference creditorAccount,
            Money instructedAmount,
            Optional<String> remittanceInformation,
            LocalDate requestedExecutionDate,
            Optional<String> idempotencyKey
    ) {}

    record InitiationResult(PaymentOrder paymentOrder, boolean created) {}
}
