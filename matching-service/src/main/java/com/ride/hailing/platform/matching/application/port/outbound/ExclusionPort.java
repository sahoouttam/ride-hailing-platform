package com.ride.hailing.platform.matching.application.port.outbound;

import java.util.Set;
import java.util.UUID;

public interface ExclusionPort {
    
    Set<UUID> excludedDrivers(UUID tripId);

    void exclude(UUID tripId, UUID driverId);

    void clear(UUID tripId);
}
