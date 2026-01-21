package com.jolivarez.paymentinitiation.adapter.in.web;

import com.jolivarez.paymentinitiation.adapter.in.web.api.PaymentOrderApi;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrder;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderInitiationRequest;
import com.jolivarez.paymentinitiation.adapter.in.web.model.PaymentOrderStatus;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderCommandService;
import com.jolivarez.paymentinitiation.domain.port.in.PaymentOrderQueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Controller
public class PaymentOrderController implements PaymentOrderApi {

    private static final Logger log = LoggerFactory.getLogger(PaymentOrderController.class);

    private final PaymentOrderCommandService commandService;
    private final PaymentOrderQueryService queryService;
    private final PaymentOrderMapper mapper;

    public PaymentOrderController(PaymentOrderCommandService commandService,
                                  PaymentOrderQueryService queryService,
                                  PaymentOrderMapper mapper) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.mapper = mapper;
    }

    @Override
    public Mono<ResponseEntity<PaymentOrder>> initiatePaymentOrder(Mono<PaymentOrderInitiationRequest> paymentOrderInitiationRequest,
                                                                   ServerWebExchange exchange) {
        var headers = exchange.getRequest().getHeaders();
        String idempotencyKey = headers.getFirst("Idempotency-Key");
        String xRequestId = headers.getFirst("X-Request-Id");

        return paymentOrderInitiationRequest
                .map(request -> mapper.toCommand(request, idempotencyKey))
                .flatMap(commandService::initiate)
                .map(result -> {
                    ResponseEntity.BodyBuilder builder = ResponseEntity.created(
                            mapper.buildLocation(result, exchange.getRequest().getURI()));
                    if (!result.created()) {
                        builder.header("Idempotent-Replay", "true");
                    }
                    return builder.body(mapper.toResponse(result.paymentOrder()));
                })
                .onErrorResume(throwable -> {
                    log.error("Error initiating payment order. idempotencyKey={}, xRequestId={}", idempotencyKey, xRequestId, throwable);
                    return Mono.error(throwable);
                });
    }

    @Override
    public Mono<ResponseEntity<PaymentOrder>> retrievePaymentOrder(String id, ServerWebExchange exchange) {
        return queryService.getById(id)
                .map(mapper::toResponse)
                .map(ResponseEntity::ok)
                .onErrorResume(throwable -> {
                    log.error("Error retrieving payment order {}", id, throwable);
                    return Mono.error(throwable);
                });
    }

    @Override
    public Mono<ResponseEntity<PaymentOrderStatus>> retrievePaymentOrderStatus(String id, ServerWebExchange exchange) {
        return queryService.getStatusById(id)
                .map(mapper::toStatusResponse)
                .map(ResponseEntity::ok)
                .onErrorResume(throwable -> {
                    log.error("Error retrieving payment order status {}", id, throwable);
                    return Mono.error(throwable);
                });
    }
}
