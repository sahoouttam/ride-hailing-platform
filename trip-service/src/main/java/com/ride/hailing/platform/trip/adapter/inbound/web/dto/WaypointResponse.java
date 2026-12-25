package com.ride.hailing.platform.trip.adapter.inbound.web.dto;

import com.ride.hailing.platform.trip.domain.model.WaypointType;

public record WaypointResponse(
        int sequence,
        WaypointType waypointType,
        double latitude,
        double longitude
) {}