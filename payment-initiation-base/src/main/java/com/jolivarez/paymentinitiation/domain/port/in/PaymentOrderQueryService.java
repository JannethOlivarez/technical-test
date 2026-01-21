package com.jolivarez.paymentinitiation.domain.port.in;

import com.jolivarez.paymentinitiation.domain.model.PaymentOrder;
import reactor.core.publisher.Mono;

public interface PaymentOrderQueryService {

    Mono<PaymentOrder> getById(String id);

    Mono<PaymentOrder> getStatusById(String id);
}
