package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TripFareJpaRepository extends JpaRepository<TripFareJpaEntity, UUID> {
}
