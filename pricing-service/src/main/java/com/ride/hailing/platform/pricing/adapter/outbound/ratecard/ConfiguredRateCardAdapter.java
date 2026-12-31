package com.ride.hailing.platform.pricing.adapter.outbound.ratecard;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.pricing.application.port.outbound.RateCardPort;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.domain.model.RateCard;

@Component
public class ConfiguredRateCardAdapter implements RateCardPort {

    private final RateCard rateCard;

    public ConfiguredRateCardAdapter(
            @Value("${pricing.rate-card.currency:INR}") String currency,
            @Value("${pricing.rate-card.base-fare-minor:5000}") long baseFareMinor,
            @Value("${pricing.rate-card.per-km-minor:1200}") long perKmMinor,
            @Value("${pricing.rate-card.per-minute-minor:200}") long perMinuteMinor,
            @Value("${pricing.rate-card.minimum-fare-minor:8000}") long minimumFareMinor,
            @Value("${pricing.rate-card.surge-multiplier:1.0}") BigDecimal surgeMultiplier) {
        this.rateCard = new RateCard(
                Money.ofMinor(baseFareMinor, currency),
                Money.ofMinor(perKmMinor, currency),
                Money.ofMinor(perMinuteMinor, currency),
                Money.ofMinor(minimumFareMinor, currency),
                surgeMultiplier);
    }

    @Override
    public RateCard current() {
        return rateCard;
    }
}