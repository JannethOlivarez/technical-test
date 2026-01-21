package com.jolivarez.paymentinitiation.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jolivarez.paymentinitiation.adapter.in.web.model.ProblemDetails;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;

class ProblemDetailsExceptionHandlerTest {

    private final ProblemDetailsExceptionHandler handler = new ProblemDetailsExceptionHandler();

    @Test
    void handleNotFoundBuildsProperProblem() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders/PO-1");

        var response = handler.handleNotFound(
                new PaymentOrderNotFoundException("Missing"), exchange).block();
        ProblemDetails problem = response != null ? response.getBody() : null;

        assertThat(problem).isNotNull();
        assertThat(problem.getType()).isEqualTo("https://api.payment-initiation/problems/not-found");
        assertThat(problem.getDetail()).isEqualTo("Missing");
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
    }

    @Test
    void handleConflictUsesConflictType() {
        ServerWebExchange exchange = exchange("/payment-initiation/payment-orders");

        var response = handler.handleConflict(
                new PaymentOrderAlreadyExistsException("Exists"), exchange).block();
        ProblemDetails problem = response != null ? response.getBody() : null;

        assertThat(problem).isNotNull();
        assertThat(problem.getType()).isEqualTo("https://api.payment-initiation/problems/conflict");
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
    }

    @Test
    void handleConstraintViolationFormatsDetail() {
        ConstraintViolation<?> violation = Mockito.mock(ConstraintViolation.class);
        Path path = Mockito.mock(Path.class);
        Mockito.when(path.toString()).thenReturn("requestedExecutionDate");
        Mockito.when(violation.getPropertyPath()).thenReturn(path);
        Mockito.when(violation.getMessage()).thenReturn("must be in the future");
        ConstraintViolationException exception = new ConstraintViolationException(Set.of(violation));

        var response = handler.handleUnprocessable(exception,
                exchange("/payment-initiation/payment-orders"))
                .block();
        ProblemDetails problem = response != null ? response.getBody() : null;

        assertThat(problem).isNotNull();
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.value());
        assertThat(problem.getDetail()).contains("requestedExecutionDate: must be in the future");
    }

    @Test
    void handleIllegalArgumentPropagatesMessage() {
        var response = handler.handleUnprocessable(
                new IllegalArgumentException("Invalid IBAN"),
                exchange("/payment-initiation/payment-orders"))
                .block();
        ProblemDetails problem = response != null ? response.getBody() : null;

        assertThat(problem).isNotNull();
        assertThat(problem.getDetail()).isEqualTo("Invalid IBAN");
    }

    @Test
    void handleServerWebInputReturnsBadRequest() {
        var response = handler.handleServerWebInputException(
                        new ServerWebInputException("Malformed body"),
                        new HttpHeaders(),
                        HttpStatus.BAD_REQUEST,
                        exchange("/payment-initiation/payment-orders"))
                .block();
        ProblemDetails problem = extractProblem(response);

        assertThat(problem).isNotNull();
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(problem.getDetail()).isEqualTo("Malformed body");
    }

    @Test
    void handleUnexpectedFallsBackToInternalError() {
        var response = handler.handleUnexpected(
                        new RuntimeException("boom"),
                        exchange("/payment-initiation/payment-orders"))
                .block();
        ProblemDetails problem = extractProblem(response);

        assertThat(problem).isNotNull();
        assertThat(problem.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(problem.getType()).isEqualTo("https://api.payment-initiation/problems/internal-error");
    }

    private ServerWebExchange exchange(String path) {
        MockServerHttpRequest request = MockServerHttpRequest.get(path).build();
        return MockServerWebExchange.from(request);
    }

    private ProblemDetails extractProblem(ResponseEntity<?> response) {
        if (response == null) {
            return null;
        }
        Object body = response.getBody();
        return body instanceof ProblemDetails problem ? problem : null;
    }
}
