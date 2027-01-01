package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.util.List;
import java.util.UUID;

public record ExcludedDrivers(List<UUID> driverIds) {

    public ExcludedDrivers {
        driverIds = List.copyOf(driverIds);
    }
}