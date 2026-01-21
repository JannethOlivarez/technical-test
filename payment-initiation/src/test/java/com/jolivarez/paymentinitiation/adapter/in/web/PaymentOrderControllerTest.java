package com.jolivarez.paymentinitiation.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jolivarez.paymentinitiation.adapter.in.web.model.AccountReference;
import com.jolivarez.paymentinitiation.adapter.in.web.model.Money;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderInitiationRequest;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import com.jolivarez.paymentinitiation.domain.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderQueryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = PaymentOrderController.class)
@Import({PaymentOrderMapper.class, ProblemDetailsExceptionHandler.class, JsonNullableTestConfiguration.class})
class PaymentOrderControllerTest {

    private static final String BASE_PATH = "/payment-initiation/payment-orders";
    private static final String DEBTOR_IBAN = "DE44500105175407324931";
    private static final String CREDITOR_IBAN = "FR1420041010050500013M02606";
    private static final LocalDate REQUESTED_DATE = LocalDate.parse("2024-04-01");
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.of(2024, 4, 1, 10, 15, 30, 0, ZoneOffset.UTC);
    private static final OffsetDateTime UPDATED_AT = CREATED_AT.plusDays(1);

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private PaymentOrderCommandService commandService;

    @MockBean
    private PaymentOrderQueryService queryService;

    @Test
    void initiatePaymentOrderReturnsCreatedResponse() {
        PaymentOrder paymentOrder = paymentOrder("PO-1000", PaymentOrderStatus.RECEIVED, "IDEMP-123");
        when(commandService.initiate(any())).thenReturn(Mono.just(new PaymentOrderCommandService.InitiationResult(paymentOrder, true)));

        webTestClient.post()
                .uri(BASE_PATH)
                .header("Idempotency-Key", "IDEMP-123")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequest())
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals("Location", BASE_PATH + "/" + paymentOrder.id())
                .expectHeader().doesNotExist("Idempotent-Replay")
                .expectBody()
                .jsonPath("$.id").isEqualTo(paymentOrder.id())
                .jsonPath("$.externalReference").isEqualTo(paymentOrder.externalReference())
                .jsonPath("$.debtorAccount.iban").isEqualTo(paymentOrder.debtorAccount().iban())
                .jsonPath("$.creditorAccount.iban").isEqualTo(paymentOrder.creditorAccount().iban())
                .jsonPath("$.instructedAmount.amount").isEqualTo(paymentOrder.instructedAmount().amount().doubleValue())
                .jsonPath("$.status").isEqualTo(paymentOrder.status().name());
    }

    @Test
    void initiatePaymentOrderReturnsExistingResourceWhenIdempotent() {
        PaymentOrder paymentOrder = paymentOrder("PO-1000", PaymentOrderStatus.RECEIVED, "IDEMP-123");
        when(commandService.initiate(any())).thenReturn(Mono.just(new PaymentOrderCommandService.InitiationResult(paymentOrder, false)));

        webTestClient.post()
                .uri(BASE_PATH)
                .header("Idempotency-Key", "IDEMP-123")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequest())
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().valueEquals("Idempotent-Replay", "true")
                .expectHeader().valueEquals("Location", BASE_PATH + "/" + paymentOrder.id())
                .expectBody()
                .jsonPath("$.id").isEqualTo(paymentOrder.id())
                .jsonPath("$.externalReference").isEqualTo(paymentOrder.externalReference())
                .jsonPath("$.status").isEqualTo(paymentOrder.status().name());
    }

    @Test
    void initiatePaymentOrderReturnsConflictWhenAlreadyExists() {
        when(commandService.initiate(any())).thenReturn(Mono.error(new PaymentOrderAlreadyExistsException("conflict")));

        webTestClient.post()
                .uri(BASE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequest())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/conflict")
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").isEqualTo("conflict");
    }

    @Test
    void initiatePaymentOrderReturnsUnprocessableForInvalidIban() {
        PaymentOrderInitiationRequest invalidRequest = sampleRequest();
        invalidRequest.getDebtorAccount().setIban("INVALID");

        webTestClient.post()
                .uri(BASE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(invalidRequest)
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/validation")
                .jsonPath("$.status").isEqualTo(422);

        verify(commandService, never()).initiate(any());
    }

    @Test
    void initiatePaymentOrderReturnsInternalServerErrorOnUnexpectedFailure() {
        when(commandService.initiate(any())).thenReturn(Mono.error(new RuntimeException("boom")));

        webTestClient.post()
                .uri(BASE_PATH)
                .header("Idempotency-Key", "IDEMP-500")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(sampleRequest())
                .exchange()
                .expectStatus().isEqualTo(500)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/internal-error")
                .jsonPath("$.status").isEqualTo(500)
                .jsonPath("$.detail").isEqualTo("An unexpected error occurred");
    }

    @Test
    void retrievePaymentOrderReturnsOk() {
        PaymentOrder paymentOrder = paymentOrder("PO-2000", PaymentOrderStatus.VALIDATED, null);
        when(queryService.getById(paymentOrder.id())).thenReturn(Mono.just(paymentOrder));

        webTestClient.get()
                .uri(BASE_PATH + "/" + paymentOrder.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(paymentOrder.id())
                .jsonPath("$.status").isEqualTo(paymentOrder.status().name());
    }

    @Test
    void retrievePaymentOrderStatusReturnsOk() {
        PaymentOrder paymentOrder = paymentOrder("PO-3000", PaymentOrderStatus.PENDING, null);
        when(queryService.getStatusById(paymentOrder.id())).thenReturn(Mono.just(paymentOrder));

        webTestClient.get()
                .uri(BASE_PATH + "/" + paymentOrder.id() + "/status")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(paymentOrder.id())
                .jsonPath("$.status").isEqualTo(paymentOrder.status().name())
                .jsonPath("$.lastUpdate").isEqualTo(paymentOrder.updatedAt().toString());
    }

    @Test
    void retrievePaymentOrderStatusReturnsNotFoundProblem() {
        when(queryService.getStatusById("PO-404")).thenReturn(Mono.error(new PaymentOrderNotFoundException("Payment order PO-404 not found")));

        webTestClient.get()
                .uri(BASE_PATH + "/PO-404/status")
                .exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/not-found")
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.detail").isEqualTo("Payment order PO-404 not found");
    }

    @Test
    void retrievePaymentOrderReturnsNotFoundProblem() {
        when(queryService.getById("PO-404")).thenReturn(Mono.error(new PaymentOrderNotFoundException("Payment order PO-404 not found")));

        webTestClient.get()
                .uri(BASE_PATH + "/PO-404")
                .exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.payment-initiation/problems/not-found")
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.detail").isEqualTo("Payment order PO-404 not found");
    }

    private PaymentOrder paymentOrder(String id, PaymentOrderStatus status, String idempotencyKey) {
        return PaymentOrder.restore(
                id,
                "EXT-" + id,
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of(DEBTOR_IBAN),
                com.jolivarez.paymentinitiation.domain.model.AccountReference.of(CREDITOR_IBAN),
                com.jolivarez.paymentinitiation.domain.model.Money.of(new BigDecimal("125.50"), "EUR"),
                "Invoice payment",
                REQUESTED_DATE,
                status,
                CREATED_AT,
                UPDATED_AT,
                idempotencyKey
        );
    }

    private PaymentOrderInitiationRequest sampleRequest() {
        return new PaymentOrderInitiationRequest()
                .externalReference("EXT-REQUEST")
                .debtorAccount(new AccountReference().iban(DEBTOR_IBAN))
                .creditorAccount(new AccountReference().iban(CREDITOR_IBAN))
                .instructedAmount(new Money(new BigDecimal("125.50"), "EUR"))
                .remittanceInformation("Invoice payment")
                .requestedExecutionDate(REQUESTED_DATE);
    }
}
