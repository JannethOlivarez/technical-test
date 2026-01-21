package com.jolivarez.paymentinitiation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jolivarez.paymentinitiation.application.metrics.PaymentOrderMetrics;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import com.jolivarez.paymentinitiation.domain.model.AccountReference;
import com.jolivarez.paymentinitiation.domain.model.Money;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService;
import com.jolivarez.paymentinitiation.domain.port.out.PaymentOrderRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class PaymentOrderApplicationServiceTest {

    private static final String PAYMENT_ORDER_ID = "PO-123";
    private static final String EXTERNAL_REFERENCE = "EXT-123";
    private static final String IDEMPOTENCY_KEY = "IDEMP-123";
    private static final LocalDate REQUESTED_DATE = LocalDate.of(2024, 2, 2);
    private static final Instant NOW_INSTANT = Instant.parse("2024-02-02T10:15:30Z");

    @Mock
    private PaymentOrderRepository repository;

    @Mock
    private PaymentOrderMetrics metrics;

    @Captor
    private ArgumentCaptor<PaymentOrder> paymentOrderCaptor;

    private PaymentOrderApplicationService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW_INSTANT, ZoneId.of("UTC"));
        service = new PaymentOrderApplicationService(repository, fixedClock, metrics);
    }

    @Test
    void initiateCreatesNewPaymentOrderWhenNoIdempotencyHit() {
        when(repository.existsByExternalReference(EXTERNAL_REFERENCE)).thenReturn(Mono.just(Boolean.FALSE));
        when(repository.save(any(PaymentOrder.class))).thenReturn(Mono.defer(() -> Mono.just(paymentOrderPersisted(true))));
        when(repository.findByIdempotencyKey(IDEMPOTENCY_KEY)).thenReturn(Mono.empty());

        var command = defaultCommand(Optional.of(IDEMPOTENCY_KEY));

        StepVerifier.create(service.initiate(command))
                .expectNextMatches(result -> result.created() && result.paymentOrder().externalReference().equals(EXTERNAL_REFERENCE))
                .verifyComplete();

        verify(repository).save(paymentOrderCaptor.capture());
        PaymentOrder saved = paymentOrderCaptor.getValue();
        assertThat(saved.id()).isNotNull();
        assertThat(saved.status()).isEqualTo(PaymentOrderStatus.RECEIVED);
        assertThat(saved.createdAt()).isEqualTo(NOW_INSTANT.atOffset(ZoneOffset.UTC));
        assertThat(saved.updatedAt()).isEqualTo(NOW_INSTANT.atOffset(ZoneOffset.UTC));
        assertThat(saved.idempotencyKey()).isEqualTo(IDEMPOTENCY_KEY);
        verify(metrics).recordInitiated();
        verify(metrics, never()).recordIdempotentHit();
    }

    @Test
    void initiateReturnsExistingWhenIdempotencyKeyFound() {
        PaymentOrder existing = paymentOrderPersisted(true);
        when(repository.findByIdempotencyKey(IDEMPOTENCY_KEY)).thenReturn(Mono.just(existing));

        StepVerifier.create(service.initiate(defaultCommand(Optional.of(IDEMPOTENCY_KEY))))
                .expectNextMatches(result -> !result.created() && result.paymentOrder().equals(existing))
                .verifyComplete();

        verify(repository, never()).save(any());
        verify(metrics).recordIdempotentHit();
        verify(metrics, never()).recordInitiated();
    }

    @Test
    void initiateThrowsConflictWhenExternalReferenceExists() {
        when(repository.findByIdempotencyKey(IDEMPOTENCY_KEY)).thenReturn(Mono.empty());
        when(repository.existsByExternalReference(EXTERNAL_REFERENCE)).thenReturn(Mono.just(Boolean.TRUE));

        StepVerifier.create(service.initiate(defaultCommand(Optional.of(IDEMPOTENCY_KEY))))
                .expectErrorSatisfies(throwable -> assertThat(throwable)
                        .isInstanceOf(PaymentOrderAlreadyExistsException.class)
                        .hasMessageContaining(EXTERNAL_REFERENCE))
                .verify();

        verify(metrics).recordConflict();
        verify(repository, never()).save(any());
    }

    @Test
    void initiateHandlesMissingIdempotencyKey() {
        when(repository.existsByExternalReference(EXTERNAL_REFERENCE)).thenReturn(Mono.just(Boolean.FALSE));
        when(repository.save(any(PaymentOrder.class))).thenReturn(Mono.defer(() -> Mono.just(paymentOrderPersisted(false))));

        StepVerifier.create(service.initiate(defaultCommand(Optional.empty())))
                .expectNextMatches(result -> result.created() && result.paymentOrder().idempotencyKey() == null)
                .verifyComplete();

        verify(metrics).recordInitiated();
    }

    @Test
    void getByIdReturnsPaymentOrder() {
        PaymentOrder paymentOrder = paymentOrderPersisted(false);
        when(repository.findById(PAYMENT_ORDER_ID)).thenReturn(Mono.just(paymentOrder));

        StepVerifier.create(service.getById(PAYMENT_ORDER_ID))
                .expectNext(paymentOrder)
                .verifyComplete();
    }

    @Test
    void getByIdThrowsWhenNotFound() {
        when(repository.findById(PAYMENT_ORDER_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.getById(PAYMENT_ORDER_ID))
                .expectError(PaymentOrderNotFoundException.class)
                .verify();
    }

    @Test
    void getStatusByIdDelegatesToGetById() {
        PaymentOrder paymentOrder = paymentOrderPersisted(false);
        when(repository.findById(PAYMENT_ORDER_ID)).thenReturn(Mono.just(paymentOrder));

        StepVerifier.create(service.getStatusById(PAYMENT_ORDER_ID))
                .expectNext(paymentOrder)
                .verifyComplete();
    }

    private PaymentOrderCommandService.InitiatePaymentOrderCommand defaultCommand(Optional<String> idempotency) {
        return new PaymentOrderCommandService.InitiatePaymentOrderCommand(
                EXTERNAL_REFERENCE,
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR1420041010050500013M02606"),
                Money.of(new BigDecimal("125.25"), "EUR"),
                Optional.of("Invoice payment"),
                REQUESTED_DATE,
                idempotency
        );
    }

    private PaymentOrder paymentOrderPersisted(boolean withIdempotency) {
        return PaymentOrder.restore(
                withIdempotency ? PAYMENT_ORDER_ID : PAYMENT_ORDER_ID + "-NOIDEM",
                EXTERNAL_REFERENCE,
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR1420041010050500013M02606"),
                Money.of(new BigDecimal("125.25"), "EUR"),
                "Invoice payment",
                REQUESTED_DATE,
                withIdempotency ? PaymentOrderStatus.RECEIVED : PaymentOrderStatus.INITIATED,
                NOW_INSTANT.atOffset(ZoneOffset.UTC),
                NOW_INSTANT.plus(1, ChronoUnit.DAYS).atOffset(ZoneOffset.UTC),
                withIdempotency ? IDEMPOTENCY_KEY : null
        );
    }
}
