package com.ride.hailing.platform.trip.adapter.inbound.web.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTripRequest(
        @NotNull UUID riderId,
        @NotNull UUID paymentMethodId,
        @NotNull @Size(min = 2) List<@Valid WaypointInput> waypoints
) {}