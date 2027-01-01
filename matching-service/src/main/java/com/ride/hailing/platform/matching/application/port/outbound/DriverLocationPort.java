package com.ride.hailing.platform.matching.application.port.outbound;

import java.util.List;

import com.ride.hailing.platform.matching.domain.model.DriverLocation;

public interface DriverLocationPort {
    
    void save(DriverLocation location);

    List<DriverLocation> findAll();
}
