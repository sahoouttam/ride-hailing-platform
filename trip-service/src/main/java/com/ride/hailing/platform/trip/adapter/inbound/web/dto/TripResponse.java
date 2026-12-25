package com.ride.hailing.platform.trip.adapter.inbound.web.dto;

import java.util.List;
import java.util.UUID;

public record TripResponse(
        UUID tripId,
        String tripStatus,
        UUID riderId,
        UUID driverId,
        MoneyResponse estimatedFare,
        MoneyResponse finalFare,
        List<WaypointResponse> waypoints
) {}