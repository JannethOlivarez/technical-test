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
        metrics.recordInitiated();

        double value = registry.get("payment_orders_initiated_total").counter().count();
        assertThat(value).isEqualTo(2d);
    }

    @Test
    void recordIdempotentHitIncrementsCounter() {
        metrics.recordIdempotentHit();

        double value = registry.get("payment_orders_idempotent_hits_total").counter().count();
        assertThat(value).isEqualTo(1d);
    }

    @Test
    void recordConflictIncrementsCounter() {
        metrics.recordConflict();
        metrics.recordConflict();
        metrics.recordConflict();

        double value = registry.get("payment_orders_conflicts_total").counter().count();
        assertThat(value).isEqualTo(3d);
    }
}
