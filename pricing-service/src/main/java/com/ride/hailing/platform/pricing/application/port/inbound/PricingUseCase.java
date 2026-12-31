package com.ride.hailing.platform.pricing.application.port.inbound;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.model.Distance;
import com.ride.hailing.platform.pricing.domain.model.GeoPoint;

public interface PricingUseCase {
    
    void estimateFare(UUID messageId, UUID tripId, List<GeoPoint> waypoints);

    void finalizeFare(UUID messageId, UUID tripId, Distance actualDistance, Duration actualDuration);
}
