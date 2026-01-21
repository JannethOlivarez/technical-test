package com.jolivarez.paymentinitiation.application.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class PaymentOrderMetrics {

    private final Counter initiatedCounter;
    private final Counter idempotentCounter;
    private final Counter conflictCounter;

    public PaymentOrderMetrics(MeterRegistry meterRegistry) {
        this.initiatedCounter = Counter.builder("payment_orders_initiated_total")
                .description("Total payment orders successfully initiated")
                .register(meterRegistry);
        this.idempotentCounter = Counter.builder("payment_orders_idempotent_hits_total")
                .description("Idempotent payment order requests returning cached result")
                .register(meterRegistry);
        this.conflictCounter = Counter.builder("payment_orders_conflicts_total")
                .description("Payment order conflicts due to duplicate external references")
                .register(meterRegistry);
    }

    public void recordInitiated() {
        initiatedCounter.increment();
    }

    public void recordIdempotentHit() {
        idempotentCounter.increment();
    }

    public void recordConflict() {
        conflictCounter.increment();
    }
}
