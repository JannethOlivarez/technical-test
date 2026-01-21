package com.jolivarez.paymentinitiation.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.jolivarez.paymentinitiation.adapter.in.web.model.ProblemDetails;
import com.jolivarez.paymentinitiation.config.JacksonConfig;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import com.jolivarez.paymentinitiation.domain.model.AccountReference;
import com.jolivarez.paymentinitiation.domain.model.Money;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService.InitiatePaymentOrderCommand;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService.InitiationResult;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(PaymentOrderController.class)
@Import({JacksonConfig.class, PaymentOrderMapper.class, ProblemDetailsExceptionHandler.class})
class PaymentOrderControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private PaymentOrderCommandService commandService;

    @MockBean
    private PaymentOrderQueryService queryService;

    @Test
    void initiatePaymentOrderCreatesNewOrder() {
        PaymentOrder domainOrder = samplePaymentOrder(PaymentOrderStatus.RECEIVED);

        when(commandService.initiate(any())).thenReturn(Mono.just(new InitiationResult(domainOrder, true)));

        webTestClient.post()
                .uri("/payment-initiation/payment-orders")
                .header("Idempotency-Key", "IDEMP-123")
                .header("X-Request-Id", "REQUEST-001")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequestPayload())
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueMatches("Location", ".*/" + domainOrder.id())
                .expectHeader().doesNotExist("Idempotent-Replay")
                .expectBody()
                .jsonPath("$.id").isEqualTo(domainOrder.id())
                .jsonPath("$.status").isEqualTo(domainOrder.status().name())
                .jsonPath("$.requestedExecutionDate").isEqualTo(domainOrder.requestedExecutionDate().toString());

        ArgumentCaptor<InitiatePaymentOrderCommand> captor = ArgumentCaptor.forClass(InitiatePaymentOrderCommand.class);
        verify(commandService).initiate(captor.capture());
        assertThat(captor.getValue().idempotencyKey()).contains("IDEMP-123");
        assertThat(captor.getValue().remittanceInformation()).contains("Invoice 123");
        verifyNoMoreInteractions(commandService);
    }

    @Test
    void initiatePaymentOrderReturnsIdempotentReplayWhenExisting() {
        PaymentOrder domainOrder = samplePaymentOrder(PaymentOrderStatus.RECEIVED);

        when(commandService.initiate(any())).thenReturn(Mono.just(new InitiationResult(domainOrder, false)));

        webTestClient.post()
                .uri("/payment-initiation/payment-orders")
                .header("Idempotency-Key", "IDEMP-123")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequestPayload())
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals("Idempotent-Replay", "true")
                .expectBody()
                .jsonPath("$.id").isEqualTo(domainOrder.id());

        verify(commandService).initiate(any());
        verifyNoMoreInteractions(commandService);
    }

    @Test
    void retrievePaymentOrderReturnsOrder() {
        PaymentOrder domainOrder = samplePaymentOrder(PaymentOrderStatus.VALIDATED);
        when(queryService.getById(domainOrder.id())).thenReturn(Mono.just(domainOrder));

        webTestClient.get()
                .uri("/payment-initiation/payment-orders/{id}", domainOrder.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(domainOrder.id())
                .jsonPath("$.status").isEqualTo(domainOrder.status().name())
                .jsonPath("$.requestedExecutionDate").isEqualTo(domainOrder.requestedExecutionDate().toString());

        verify(queryService).getById(domainOrder.id());
        verifyNoMoreInteractions(queryService);
    }

    @Test
    void retrievePaymentOrderStatusReturnsLatestStatus() {
        PaymentOrder domainOrder = samplePaymentOrder(PaymentOrderStatus.INITIATED);
        when(queryService.getStatusById(domainOrder.id())).thenReturn(Mono.just(domainOrder));

        webTestClient.get()
                .uri("/payment-initiation/payment-orders/{id}/status", domainOrder.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(domainOrder.id())
                .jsonPath("$.status").isEqualTo(domainOrder.status().name())
                .jsonPath("$.lastUpdate").isEqualTo("2026-01-20T21:00:00Z");

        verify(queryService).getStatusById(domainOrder.id());
        verifyNoMoreInteractions(queryService);
    }

    @Test
    void initiatePaymentOrderWhenConflictReturnsProblemDetails() {
        when(commandService.initiate(any())).thenReturn(Mono.error(new PaymentOrderAlreadyExistsException("Duplicate")));

        webTestClient.post()
                .uri("/payment-initiation/payment-orders")
                .header("Idempotency-Key", "IDEMP-123")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequestPayload())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectHeader().contentType("application/problem+json")
                .expectBody(ProblemDetails.class)
                .consumeWith(result -> {
                    ProblemDetails problem = result.getResponseBody();
                    assertThat(problem).isNotNull();
                    assertThat(problem.getType()).isEqualTo("https://api.payment-initiation/problems/conflict");
                    assertThat(problem.getDetail()).isEqualTo("Duplicate");
                });
    }

    @Test
    void initiatePaymentOrderWhenValidationFailsReturnsUnprocessableProblem() {
        when(commandService.initiate(any())).thenReturn(Mono.error(new IllegalArgumentException("Invalid amount")));

        webTestClient.post()
                .uri("/payment-initiation/payment-orders")
                .header("Idempotency-Key", "IDEMP-456")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequestPayload())
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectHeader().contentType("application/problem+json")
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/validation")
                .jsonPath("$.detail").isEqualTo("Invalid amount");
    }

    @Test
    void retrievePaymentOrderWhenMissingReturnsNotFoundProblem() {
        when(queryService.getById("PO-404")).thenReturn(Mono.error(new PaymentOrderNotFoundException("Not found")));

        webTestClient.get()
                .uri("/payment-initiation/payment-orders/{id}", "PO-404")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/not-found")
                .jsonPath("$.detail").isEqualTo("Not found");
    }

    @Test
    void retrievePaymentOrderStatusWhenServiceFailsReturnsInternalErrorProblem() {
        when(queryService.getStatusById("PO-123")).thenReturn(Mono.error(new RuntimeException("boom")));

        webTestClient.get()
                .uri("/payment-initiation/payment-orders/{id}/status", "PO-123")
                .exchange()
                .expectStatus().is5xxServerError()
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/internal-error")
                .jsonPath("$.detail").isEqualTo("An unexpected error occurred");
    }

    private PaymentOrder samplePaymentOrder(PaymentOrderStatus status) {
        return PaymentOrder.restore(
                "PO-123456",
                "EXT-123",
                AccountReference.of("DE44500105175407324931"),
                AccountReference.of("FR7630006000011234567890189"),
                Money.of(new BigDecimal("150.10"), "EUR"),
                "Invoice 123",
                LocalDate.of(2026, 1, 21),
                status,
                OffsetDateTime.parse("2026-01-20T20:00:00Z"),
                OffsetDateTime.parse("2026-01-20T21:00:00Z"),
                "IDEMP-123");
    }

    private Map<String, Object> sampleRequestPayload() {
        return Map.of(
                "externalReference", "EXT-123",
                "debtorAccount", Map.of("iban", "DE44500105175407324931"),
                "creditorAccount", Map.of("iban", "FR7630006000011234567890189"),
                "instructedAmount", Map.of("amount", new BigDecimal("150.10"), "currency", "EUR"),
                "remittanceInformation", "Invoice 123",
                "requestedExecutionDate", LocalDate.of(2026, 1, 21).toString());
    }
}
