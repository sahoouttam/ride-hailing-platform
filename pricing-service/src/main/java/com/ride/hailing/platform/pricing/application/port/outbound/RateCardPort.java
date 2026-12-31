package com.ride.hailing.platform.pricing.application.port.outbound;

import com.ride.hailing.platform.pricing.domain.model.RateCard;

public interface RateCardPort {
    
    RateCard current();
}
