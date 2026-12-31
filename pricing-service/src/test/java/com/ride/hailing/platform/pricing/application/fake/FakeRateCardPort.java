package com.ride.hailing.platform.pricing.application.fake;

import com.ride.hailing.platform.pricing.application.port.outbound.RateCardPort;
import com.ride.hailing.platform.pricing.domain.model.RateCard;

public class FakeRateCardPort implements RateCardPort {

    private final RateCard rateCard;

    public FakeRateCardPort(RateCard rateCard) {
        this.rateCard = rateCard;
    }

    @Override
    public RateCard current() {
        return rateCard;
    }
    
}
