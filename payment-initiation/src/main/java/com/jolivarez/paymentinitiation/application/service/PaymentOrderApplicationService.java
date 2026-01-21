package com.jolivarez.paymentinitiation.application.service;

import com.jolivarez.paymentinitiation.application.metrics.PaymentOrderMetrics;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderQueryService;
import com.jolivarez.paymentinitiation.domain.port.out.PaymentOrderRepository;
import java.time.Clock;
import java.util.Objects;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Application-layer orchestrator that implements inbound domain ports. It coordinates
 * idempotent creation and retrieval of payment orders by delegating persistence concerns
 * to the outbound repository port while keeping business rules within the domain model.
 */
@Service
public class PaymentOrderApplicationService implements PaymentOrderCommandService, PaymentOrderQueryService {

    private final PaymentOrderRepository paymentOrderRepository;
    private final Clock clock;
    private final PaymentOrderMetrics metrics;

    public PaymentOrderApplicationService(PaymentOrderRepository paymentOrderRepository, Clock clock,
                                          PaymentOrderMetrics metrics) {
        this.paymentOrderRepository = Objects.requireNonNull(paymentOrderRepository);
        this.clock = Objects.requireNonNull(clock);
        this.metrics = Objects.requireNonNull(metrics);
    }

    @Override
    public Mono<InitiationResult> initiate(InitiatePaymentOrderCommand command) {
        Objects.requireNonNull(command, "command");
        return findByIdempotencyKey(command)
                .map(existing -> new InitiationResult(existing, false))
                .doOnNext(result -> metrics.recordIdempotentHit())
                .switchIfEmpty(Mono.defer(() -> verifyExternalReference(command)
                        .then(Mono.fromSupplier(() -> PaymentOrder.initiate(
                                command.externalReference(),
                                command.debtorAccount(),
                                command.creditorAccount(),
                                command.instructedAmount(),
                                command.remittanceInformation(),
                                command.requestedExecutionDate(),
                                clock,
                                command.idempotencyKey()
                        )))
                        .flatMap(paymentOrderRepository::save)
                        .doOnNext(saved -> metrics.recordInitiated())
                        .map(saved -> new InitiationResult(saved, true))));
    }

    private Mono<Void> verifyExternalReference(InitiatePaymentOrderCommand command) {
        return paymentOrderRepository.existsByExternalReference(command.externalReference())
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? Mono.defer(() -> {
                            metrics.recordConflict();
                            return Mono.error(new PaymentOrderAlreadyExistsException(
                                    "Payment order with external reference " + command.externalReference() + " already exists"));
                        })
                        : Mono.empty());
    }

    private Mono<PaymentOrder> findByIdempotencyKey(InitiatePaymentOrderCommand command) {
        return command.idempotencyKey()
                .filter(key -> !key.isBlank())
                .map(paymentOrderRepository::findByIdempotencyKey)
                .orElseGet(Mono::empty);
    }

    @Override
    public Mono<PaymentOrder> getById(String id) {
        return paymentOrderRepository.findById(id)
                .switchIfEmpty(Mono.error(new PaymentOrderNotFoundException("Payment order " + id + " not found")));
    }

    @Override
    public Mono<PaymentOrder> getStatusById(String id) {
        return getById(id);
    }
}
