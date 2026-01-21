package com.jolivarez.paymentinitiation.adapter.in.web;

import com.jolivarez.paymentinitiation.adapter.in.web.model.ProblemDetails;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderAlreadyExistsException;
import com.jolivarez.paymentinitiation.domain.exception.PaymentOrderNotFoundException;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;

@ControllerAdvice
@Component
public class ProblemDetailsExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String VALIDATION_TYPE = "https://api.payment-initiation/problems/validation";
    private static final String CONFLICT_TYPE = "https://api.payment-initiation/problems/conflict";
    private static final String NOT_FOUND_TYPE = "https://api.payment-initiation/problems/not-found";
    private static final String INTERNAL_ERROR_TYPE = "https://api.payment-initiation/problems/internal-error";

    @ExceptionHandler(PaymentOrderNotFoundException.class)
    public Mono<ResponseEntity<ProblemDetails>> handleNotFound(PaymentOrderNotFoundException ex,
                                                               ServerWebExchange exchange) {
        return Mono.just(buildProblemResponse(HttpStatus.NOT_FOUND, NOT_FOUND_TYPE,
                ex.getMessage(), exchange.getRequest().getPath().value()));
    }

    @ExceptionHandler(PaymentOrderAlreadyExistsException.class)
    public Mono<ResponseEntity<ProblemDetails>> handleConflict(PaymentOrderAlreadyExistsException ex,
                                                               ServerWebExchange exchange) {
        return Mono.just(buildProblemResponse(HttpStatus.CONFLICT, CONFLICT_TYPE,
                ex.getMessage(), exchange.getRequest().getPath().value()));
    }

    @ExceptionHandler({IllegalArgumentException.class, ConstraintViolationException.class})
    public Mono<ResponseEntity<ProblemDetails>> handleUnprocessable(RuntimeException ex,
                                                                    ServerWebExchange exchange) {
        String detail = ex instanceof ConstraintViolationException cve
                ? formatConstraintViolations(cve)
                : ex.getMessage();
        return Mono.just(buildProblemResponse(HttpStatus.UNPROCESSABLE_ENTITY, VALIDATION_TYPE,
                detail, exchange.getRequest().getPath().value()));
    }

    @ExceptionHandler(Throwable.class)
    public Mono<ResponseEntity<ProblemDetails>> handleUnexpected(Throwable ex,
                                                                 ServerWebExchange exchange) {
        return Mono.just(buildProblemResponse(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR_TYPE,
                "An unexpected error occurred", exchange.getRequest().getPath().value()));
    }

    @Override
    protected Mono<ResponseEntity<Object>> handleWebExchangeBindException(org.springframework.web.bind.support.WebExchangeBindException ex,
                                                                          HttpHeaders headers,
                                                                          HttpStatusCode status,
                                                                          ServerWebExchange exchange) {
        String detail = formatFieldErrors(ex.getBindingResult().getFieldErrors());
        ProblemDetails problem = buildProblem(HttpStatus.UNPROCESSABLE_ENTITY, VALIDATION_TYPE,
                detail, exchange.getRequest().getPath().value());
        return Mono.just(ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem));
    }

    @Override
    protected Mono<ResponseEntity<Object>> handleServerWebInputException(ServerWebInputException ex,
                                                                         HttpHeaders headers,
                                                                         HttpStatusCode status,
                                                                         ServerWebExchange exchange) {
        ProblemDetails problem = buildProblem(HttpStatus.BAD_REQUEST, VALIDATION_TYPE,
                ex.getReason() != null ? ex.getReason() : "Invalid request payload",
                exchange.getRequest().getPath().value());
        return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem));
    }

    private ProblemDetails buildProblem(HttpStatus status,
                                        String type,
                                        String detail,
                                        String instance) {
        ProblemDetails problem = new ProblemDetails()
                .type(type)
                .title(status.getReasonPhrase())
                .status(status.value())
                .detail(detail)
                .instance(instance);
        return problem;
    }

    private ResponseEntity<ProblemDetails> buildProblemResponse(HttpStatus status,
                                                                String type,
                                                                String detail,
                                                                String instance) {
        ProblemDetails problem = buildProblem(status, type, detail, instance);
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private String formatFieldErrors(List<FieldError> errors) {
        if (errors.isEmpty()) {
            return "Request validation failed";
        }
        return errors.stream()
                .map(error -> error.getField() + ": " + (error.getDefaultMessage() != null ? error.getDefaultMessage() : "invalid"))
                .collect(Collectors.joining("; "));
    }

    private String formatConstraintViolations(ConstraintViolationException exception) {
        var violations = exception.getConstraintViolations();
        if (violations == null || violations.isEmpty()) {
            return exception.getMessage();
        }
        return violations.stream()
                .map(violation -> {
                    String field = violation.getPropertyPath() != null ? violation.getPropertyPath().toString() : "";
                    return field + ": " + violation.getMessage();
                })
                .collect(Collectors.joining("; " ));
    }
}
