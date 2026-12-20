package com.ride.hailing.platform.trip.application.port.inbound;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.Waypoint;

public class RequestTripCommand {
    
    private final UUID riderId;
    private final UUID paymentMethodId;
    private final List<Waypoint> waypoints;

    public RequestTripCommand(UUID riderId, UUID paymentMethodId, List<Waypoint> waypoints) {
        this.riderId = Objects.requireNonNull(riderId, "riderId must not be null");
        this.paymentMethodId = Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        this.waypoints = List.copyOf(Objects.requireNonNull(waypoints, "waypoints must not be null"));
    }

    public UUID getRiderId() {
        return riderId;
    }

    public UUID getPaymentMethodId() {
        return paymentMethodId;
    }

    public List<Waypoint> getWaypoints() {
        return waypoints;
    }
    
}
