package com.jolivarez.paymentinitiation.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentInitiationConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
