package com.ride.hailing.platform.pricing.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.event.FareEstimated;
import com.ride.hailing.platform.pricing.domain.event.FinalFareCalculated;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;
import com.ride.hailing.platform.pricing.domain.exception.InvalidFareStateException;

public class TripFare {
    
    private final FareId fareId;
    private final UUID tripId;
    private FareStatus fareStatus;
    private final Money estimatedFare;
    private Money finalFare;
    private final Instant createdAt;
    private Instant updatedAt;

    private final List<PricingEvent> domainEvents = new ArrayList<>();

    private TripFare(FareId fareId, UUID tripId, FareStatus fareStatus, Money estimatedFare, 
                    Money finalFare, Instant createdAt, Instant updatedAt) {
        this.fareId = fareId;
        this.tripId = tripId;
        this.fareStatus = fareStatus;
        this.estimatedFare = estimatedFare;
        this.finalFare = finalFare;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static TripFare estimate(UUID tripId, Money estimatedFare, Instant now) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(estimatedFare, "estimatedFare must not be null");
        Objects.requireNonNull(now, "now must not be null");

        FareId fareId = FareId.newId();
        TripFare tripFare = new TripFare(fareId, tripId, FareStatus.ESTIMATED, 
                                estimatedFare, null, now, now);
        FareEstimated fareEstimated = new FareEstimated(tripId, estimatedFare, now);
        tripFare.domainEvents.add(fareEstimated);
        return tripFare;
    }

    public static TripFare rehydrate(FareId fareId, UUID tripId, FareStatus status, 
            Money estimatedFare, Money finalFare, Instant createdAt, Instant updatedAt) {
        return new TripFare(fareId, tripId, status, estimatedFare, 
                    finalFare, createdAt, updatedAt);
    }

    public void finalizeFare(Money finalFare, Instant now) {
        Objects.requireNonNull(finalFare, "finalFare must not be null");
        Objects.requireNonNull(now, "now must not be null");
        if (fareStatus != FareStatus.ESTIMATED) {
            throw new InvalidFareStateException(tripId, fareStatus);
        }
        this.finalFare = finalFare;
        this.fareStatus = FareStatus.FINALIZED;
        this.updatedAt = now;

        FinalFareCalculated fareCalculated = new FinalFareCalculated(
                                            tripId, finalFare, now);
        domainEvents.add(fareCalculated);
    }

    public List<PricingEvent> pullDomainEvents() {
        List<PricingEvent> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events;
    }

    public FareId getFareId() {
        return fareId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public FareStatus getFareStatus() {
        return fareStatus;
    }

    public Money getEstimatedFare() {
        return estimatedFare;
    }

    public Money getFinalFare() {
        return finalFare;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }    
}
