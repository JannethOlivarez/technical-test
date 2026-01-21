package com.jolivarez.paymentinitiation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.jolivarez.paymentinitiation.application.metrics.PaymentOrderMetrics;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import com.jolivarez.paymentinitiation.domain.model.AccountReference;
import com.jolivarez.paymentinitiation.domain.model.Money;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService.InitiatePaymentOrderCommand;
import com.jolivarez.paymentinitiation.domain.port.out.PaymentOrderRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class PaymentOrderApplicationServiceTest {

    private final PaymentOrderRepository repository = mock(PaymentOrderRepository.class);
    private final PaymentOrderMetrics metrics = mock(PaymentOrderMetrics.class);
    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-01-20T20:00:00Z"), ZoneOffset.UTC);

    private PaymentOrderApplicationService service;

    @BeforeEach
    void setUp() {
        service = new PaymentOrderApplicationService(repository, fixedClock, metrics);
    }

    @Test
    void shouldInitiateNewPaymentOrderWhenIdempotencyMiss() {
        InitiatePaymentOrderCommand command = new InitiatePaymentOrderCommand(
                "EXT-123",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("125.45"), "USD"),
                Optional.of("Invoice 123"),
                LocalDate.of(2026, 1, 21),
                Optional.empty()
        );

        when(repository.findByIdempotencyKey(any())).thenReturn(Mono.empty());
        when(repository.existsByExternalReference(command.externalReference())).thenReturn(Mono.just(false));
        when(repository.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0, PaymentOrder.class)));

        StepVerifier.create(service.initiate(command))
                .assertNext(result -> {
                    assertThat(result.created()).isTrue();
                    PaymentOrder saved = result.paymentOrder();
                    assertThat(saved.externalReference()).isEqualTo("EXT-123");
                    assertThat(saved.status()).isEqualTo(PaymentOrderStatus.RECEIVED);
                    assertThat(saved.idempotencyKeyOptional()).isEmpty();
                })
                .verifyComplete();

        ArgumentCaptor<PaymentOrder> orderCaptor = ArgumentCaptor.forClass(PaymentOrder.class);
        verify(repository).save(orderCaptor.capture());
        assertThat(orderCaptor.getValue().createdAt()).isEqualTo(Instant.parse("2026-01-20T20:00:00Z").atOffset(ZoneOffset.UTC));
        verify(metrics).recordInitiated();
        verifyNoMoreInteractions(metrics);
    }

    @Test
    void shouldReturnExistingPaymentOrderForIdempotentRequest() {
        InitiatePaymentOrderCommand command = new InitiatePaymentOrderCommand(
                "EXT-123",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("125.45"), "USD"),
                Optional.empty(),
                LocalDate.of(2026, 1, 21),
                Optional.of("IDEMP-123")
        );
        PaymentOrder existing = PaymentOrder.restore(
                "PO-123",
                "EXT-123",
                command.debtorAccount(),
                command.creditorAccount(),
                command.instructedAmount(),
                null,
                command.requestedExecutionDate(),
                PaymentOrderStatus.RECEIVED,
                Instant.parse("2026-01-20T10:00:00Z").atOffset(ZoneOffset.UTC),
                Instant.parse("2026-01-20T12:00:00Z").atOffset(ZoneOffset.UTC),
                "IDEMP-123"
        );

        when(repository.findByIdempotencyKey("IDEMP-123")).thenReturn(Mono.just(existing));

        StepVerifier.create(service.initiate(command))
                .assertNext(result -> {
                    assertThat(result.created()).isFalse();
                    assertThat(result.paymentOrder()).isSameAs(existing);
                })
                .verifyComplete();

        verify(metrics).recordIdempotentHit();
        verifyNoMoreInteractions(metrics);
        verify(repository, never()).save(any());
    }

    @Test
    void shouldFailWhenExternalReferenceExists() {
        InitiatePaymentOrderCommand command = new InitiatePaymentOrderCommand(
                "EXT-123",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("125.45"), "USD"),
                Optional.empty(),
                LocalDate.of(2026, 1, 21),
                Optional.empty()
        );

        when(repository.findByIdempotencyKey(any())).thenReturn(Mono.empty());
        when(repository.existsByExternalReference("EXT-123")).thenReturn(Mono.just(true));

        assertThatThrownBy(() -> service.initiate(command).block())
                .isInstanceOf(PaymentOrderAlreadyExistsException.class)
                .hasMessageContaining("EXT-123");

        verify(metrics).recordConflict();
        verifyNoMoreInteractions(metrics);
        verify(repository).existsByExternalReference("EXT-123");
        verify(repository, never()).save(any());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldPropagateUnexpectedErrorsAndNotRecordMetrics() {
        InitiatePaymentOrderCommand command = new InitiatePaymentOrderCommand(
                "EXT-500",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("99.00"), "EUR"),
                Optional.empty(),
                LocalDate.of(2026, 1, 21),
                Optional.empty()
        );

        when(repository.findByIdempotencyKey(any())).thenReturn(Mono.empty());
        when(repository.existsByExternalReference("EXT-500")).thenReturn(Mono.just(false));
        when(repository.save(any())).thenReturn(Mono.error(new RuntimeException("db down")));

        StepVerifier.create(service.initiate(command))
                .expectErrorSatisfies(throwable -> assertThat(throwable)
                        .isInstanceOf(RuntimeException.class)
                        .hasMessage("db down"))
                .verify();

        verify(repository).existsByExternalReference("EXT-500");
        verify(repository).save(any());
        verifyNoInteractions(metrics);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getByIdShouldEmitNotFoundExceptionWhenMissing() {
        when(repository.findById("PO-404")).thenReturn(Mono.empty());

        StepVerifier.create(service.getById("PO-404"))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(PaymentOrderNotFoundException.class)
                        .hasMessageContaining("PO-404"))
                .verify();
    }

    @Test
    void metricsAreRecordedForConflictPath() {
        InitiatePaymentOrderCommand command = new InitiatePaymentOrderCommand(
                "EXT-999",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("10.00"), "EUR"),
                Optional.empty(),
                LocalDate.of(2026, 1, 21),
                Optional.empty()
        );

        when(repository.findByIdempotencyKey(any())).thenReturn(Mono.empty());
        when(repository.existsByExternalReference("EXT-999")).thenReturn(Mono.just(true));

        StepVerifier.create(service.initiate(command))
                .expectError(PaymentOrderAlreadyExistsException.class)
                .verify();

        verify(metrics).recordConflict();
        verifyNoMoreInteractions(metrics);
        verify(repository).existsByExternalReference("EXT-999");
        verify(repository, never()).save(any());
        verifyNoMoreInteractions(repository);
    }
}
