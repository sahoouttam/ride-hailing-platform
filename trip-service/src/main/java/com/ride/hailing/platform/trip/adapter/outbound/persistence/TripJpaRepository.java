package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TripJpaRepository extends JpaRepository<TripJpaEntity, UUID> {
    
}