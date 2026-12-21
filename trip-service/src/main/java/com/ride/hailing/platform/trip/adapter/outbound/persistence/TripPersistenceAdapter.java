package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.ride.hailing.platform.trip.application.port.outbound.TripRepositoryPort;
import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;

@Component
public class TripPersistenceAdapter implements TripRepositoryPort {

    private final TripJpaRepository tripJpaRepository;

    public TripPersistenceAdapter(TripJpaRepository tripJpaRepository) {
        this.tripJpaRepository = tripJpaRepository;
    }

    @Override
    public Trip save(Trip trip) {
        Objects.requireNonNull(trip, "trip must not be null");

        TripJpaEntity tripJpaEntity = tripJpaRepository.findById(trip.getTripId().value())
                        .map(existing -> updateEntity(existing, trip))
                        .orElseGet(() -> toNewEntity(trip));
        TripJpaEntity savedTripJpaEntity = tripJpaRepository.saveAndFlush(tripJpaEntity);
        return toDomain(savedTripJpaEntity);
    }

    @Override
    public Optional<Trip> findById(TripId tripId) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        return tripJpaRepository
                    .findById(tripId.value())
                    .map(this::toDomain);
    }

    private TripJpaEntity updateEntity(TripJpaEntity tripJpaEntity, Trip trip) {
        tripJpaEntity.setDriverId(trip.getDriverId());
        tripJpaEntity.setPaymentAuthorizationId(trip.getPaymentAuthorizationId());

        Money estimatedFare = trip.getEstimatedFare();
        tripJpaEntity.setEstimatedFareAmount(fareAmount(estimatedFare));
        tripJpaEntity.setEstimatedFareCurrency(fareCurrencyCode(estimatedFare));

        Money finalFare = trip.getFinalFare();
        tripJpaEntity.setFinalFareAmount(fareAmount(finalFare));
        tripJpaEntity.setFinalFareCurrency(fareCurrencyCode(finalFare));

        tripJpaEntity.setTripStatus(trip.getTripStatus());
        return tripJpaEntity;
    }

    private TripJpaEntity toNewEntity(Trip trip) {
        TripJpaEntity tripJpaEntity = new TripJpaEntity();
        tripJpaEntity.setId(trip.getTripId().value());
        tripJpaEntity.setRiderId(trip.getRiderId());
        tripJpaEntity.setPaymentMethodId(trip.getPaymentMethodId());
        tripJpaEntity.setRequestedAt(trip.getRequestedAt());
        tripJpaEntity.setWaypoints(toWaypointEmbeddables(trip.getWaypoints()));
        return updateEntity(tripJpaEntity, trip);
    }

    private Trip toDomain(TripJpaEntity entity) {
        return Trip.rehydrate(
                new TripId(entity.getId()),
                entity.getRiderId(),
                entity.getPaymentMethodId(),
                toDomainWaypoints(entity.getWaypoints()),
                entity.getRequestedAt(),
                entity.getDriverId(),
                entity.getPaymentAuthorizationId(),
                toMoney(entity.getEstimatedFareAmount(), entity.getEstimatedFareCurrency()),
                toMoney(entity.getFinalFareAmount(), entity.getFinalFareCurrency()),
                entity.getTripStatus(),
                entity.getVersion()
        );
    }

    private List<WaypointEmbeddable> toWaypointEmbeddables(List<Waypoint> waypoints) {
        return waypoints.stream()
                    .map(this::toWaypointEmbeddable)
                    .collect(Collectors.toList());
    }

    private List<Waypoint> toDomainWaypoints(List<WaypointEmbeddable> embeddables) {
        List<Waypoint> waypoints = new ArrayList<>();
        for (int i = 0; i < embeddables.size(); i++) {
            WaypointType waypointType = embeddables.get(i).getWaypointType();
            Location location = new Location(embeddables.get(i).getLatitude(), 
                                        embeddables.get(i).getLongitude());
            Waypoint waypoint = new Waypoint(i, waypointType, location);
            waypoints.add(waypoint);
        }
        return waypoints;
    }

    private WaypointEmbeddable toWaypointEmbeddable(Waypoint waypoint) {
        return new WaypointEmbeddable(waypoint.waypointType(), 
                waypoint.location().latitude(), waypoint.location().longitude());
    }
    
    private Money toMoney(BigDecimal amount, String currencyCode) {
        if (amount == null) return null;
        if (currencyCode == null || currencyCode.isBlank()) {
            throw new IllegalStateException("Currency code is missing for fare amount " + amount);
        }
        return Money.of(String.valueOf(amount), currencyCode.trim());
    }

    private BigDecimal fareAmount(Money money) {
        return money == null ? null : money.amount();
    }

    private String fareCurrencyCode(Money money) {
        return money == null ? null : money.currency().getCurrencyCode();
    }
}
