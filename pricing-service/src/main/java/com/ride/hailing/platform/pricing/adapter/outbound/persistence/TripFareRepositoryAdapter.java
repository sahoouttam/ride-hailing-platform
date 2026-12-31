package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.pricing.application.port.outbound.TripFareRepositoryPort;
import com.ride.hailing.platform.pricing.domain.model.FareId;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

@Component
public class TripFareRepositoryAdapter implements TripFareRepositoryPort {

    private final TripFareJpaRepository tripFareJpaRepository;
    private final TripFareMapper tripFareMapper;

    public TripFareRepositoryAdapter(TripFareJpaRepository tripFareJpaRepository, 
                                    TripFareMapper tripFareMapper) {
        this.tripFareJpaRepository = Objects.requireNonNull(tripFareJpaRepository);
        this.tripFareMapper = Objects.requireNonNull(tripFareMapper);
    }

    @Override
    @Transactional
    public void save(TripFare tripFare) {
        TripFareJpaEntity tripFareJpaEntity = tripFareJpaRepository
                        .findById(tripFare.getFareId().value())
                        .map(existing -> tripFareMapper.updateEntity(existing, tripFare))
                        .orElseGet(() -> tripFareMapper.toEntity(tripFare));
        tripFareJpaRepository.saveAndFlush(tripFareJpaEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TripFare> findByTripId(UUID tripId) {
        return tripFareJpaRepository.findById(tripId)
                            .map(tripFareMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TripFare> findById(FareId fareId) {
        return tripFareJpaRepository.findById(fareId.value())
                            .map(tripFareMapper::toDomain);
    }
}