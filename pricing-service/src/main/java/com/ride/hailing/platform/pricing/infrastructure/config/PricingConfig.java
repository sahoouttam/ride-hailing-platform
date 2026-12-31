package com.ride.hailing.platform.pricing.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.ride.hailing.platform.pricing.domain.model.FareCalculator;

@Configuration
public class PricingConfig {

    @Bean
    public FareCalculator fareCalculator() {
        return new FareCalculator();
    }
}