package com.ride.hailing.platform.matching.application.port.outbound;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ride.hailing.platform.matching.domain.model.PendingMatch;

public interface PendingMatchPort {
    
    void save(PendingMatch pendingMatch);

    Optional<PendingMatch> findByTripId(UUID tripId);

    List<PendingMatch> findAll();

    void delete(UUID tripId);
}
