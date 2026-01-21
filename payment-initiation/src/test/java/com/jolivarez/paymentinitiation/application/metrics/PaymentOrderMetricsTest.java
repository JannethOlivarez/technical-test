package com.jolivarez.paymentinitiation.application.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentOrderMetricsTest {

    private SimpleMeterRegistry registry;
    private PaymentOrderMetrics metrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new PaymentOrderMetrics(registry);
    }

    @Test
    void recordInitiatedIncrementsCounter() {
        metrics.recordInitiated();

        assertThat(registry.get("payment_orders_initiated_total").counter().count()).isEqualTo(1d);
    }

    @Test
    void recordIdempotentHitIncrementsCounter() {
        metrics.recordIdempotentHit();

        assertThat(registry.get("payment_orders_idempotent_hits_total").counter().count()).isEqualTo(1d);
    }

    @Test
    void recordConflictIncrementsCounter() {
        metrics.recordConflict();

        assertThat(registry.get("payment_orders_conflicts_total").counter().count()).isEqualTo(1d);
    }
}
