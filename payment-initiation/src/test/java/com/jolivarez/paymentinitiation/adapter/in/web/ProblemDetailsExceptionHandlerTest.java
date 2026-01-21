package com.jolivarez.paymentinitiation.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jolivarez.paymentinitiation.adapter.in.web.model.ProblemDetails;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class ProblemDetailsExceptionHandlerTest {

    private final ProblemDetailsExceptionHandler handler = new ProblemDetailsExceptionHandler();

    @Test
    void handleNotFoundReturnsProblemDetails() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders/PO-404");

        Mono<ResponseEntity<ProblemDetails>> responseMono = handler.handleNotFound(
                new PaymentOrderNotFoundException("Payment order PO-404 not found"),
                exchange);

        StepVerifier.create(responseMono)
                .assertNext(response -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    ProblemDetails body = response.getBody();
                    assertThat(body).isNotNull();
                    assertThat(body.getType()).isEqualTo("https://api.payment-initiation/problems/not-found");
                    assertThat(body.getDetail()).contains("PO-404");
                    assertThat(body.getInstance()).isEqualTo("/payment-initiation/payment-orders/PO-404");
                })
                .verifyComplete();
    }

    @Test
    void handleConflictReturnsProblemDetails() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders");

        Mono<ResponseEntity<ProblemDetails>> responseMono = handler.handleConflict(
                new PaymentOrderAlreadyExistsException("Conflict"),
                exchange);

        StepVerifier.create(responseMono)
                .assertNext(response -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    ProblemDetails body = response.getBody();
                    assertThat(body).isNotNull();
                    assertThat(body.getType()).isEqualTo("https://api.payment-initiation/problems/conflict");
                    assertThat(body.getDetail()).isEqualTo("Conflict");
                })
                .verifyComplete();
    }

    @Test
    void handleUnprocessableReturnsValidationProblem() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders");

        Mono<ResponseEntity<ProblemDetails>> responseMono = handler.handleUnprocessable(
                new IllegalArgumentException("Invalid data"),
                exchange);

        StepVerifier.create(responseMono)
                .assertNext(response -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    ProblemDetails body = response.getBody();
                    assertThat(body).isNotNull();
                    assertThat(body.getType()).isEqualTo("https://api.payment-initiation/problems/validation");
                    assertThat(body.getDetail()).contains("Invalid data");
                })
                .verifyComplete();
    }

    @Test
    void handleUnexpectedReturnsInternalProblem() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders");

        Mono<ResponseEntity<ProblemDetails>> responseMono = handler.handleUnexpected(
                new RuntimeException("boom"),
                exchange);

        StepVerifier.create(responseMono)
                .assertNext(response -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                    ProblemDetails body = response.getBody();
                    assertThat(body).isNotNull();
                    assertThat(body.getType()).isEqualTo("https://api.payment-initiation/problems/internal-error");
                    assertThat(body.getDetail()).isEqualTo("An unexpected error occurred");
                })
                .verifyComplete();
    }

    @Test
    void handleServerWebInputExceptionReturnsBadRequestProblem() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders");
        ServerWebInputException exception = new ServerWebInputException("Malformed JSON");

        StepVerifier.create(handler.handleServerWebInputException(exception, null, null, exchange))
                .assertNext(response -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(response.getBody()).isInstanceOf(ProblemDetails.class);
                    ProblemDetails body = (ProblemDetails) response.getBody();
                    assertThat(body.getType()).isEqualTo("https://api.payment-initiation/problems/validation");
                    assertThat(body.getDetail()).isEqualTo("Malformed JSON");
                })
                .verifyComplete();
    }

    private ServerWebExchange exchange(String path) {
        MockServerHttpRequest request = MockServerHttpRequest.get(path).build();
        return MockServerWebExchange.from(request);
    }
}
