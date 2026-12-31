package com.ride.hailing.platform.pricing.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.pricing.domain.event.FareEstimated;
import com.ride.hailing.platform.pricing.domain.event.FinalFareCalculated;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;
import com.ride.hailing.platform.pricing.domain.exception.InvalidFareStateException;

public class TripFareTest {
    
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-28T10:30:00Z");

    private final UUID tripId = UUID.randomUUID();
    
    @Test
    void estimateCreatesFareAndRaisesFareEstimated() {
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        TripFare tripFare = TripFare.estimate(tripId, estimatedFare, NOW);

        assertThat(tripFare.getFareStatus()).isEqualTo(FareStatus.ESTIMATED);
        assertThat(tripFare.getEstimatedFare()).isEqualTo(estimatedFare);
        assertThat(tripFare.getFinalFare()).isNull();

        List<PricingEvent> events = tripFare.pullDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(FareEstimated.class);
        assertThat(events.get(0).getTripId()).isEqualTo(tripId);
    }

    @Test
    void finalizeFareMovesToFinalizedAndRaisesEvent() {
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        TripFare tripFare = TripFare.estimate(tripId, estimatedFare, NOW);
        tripFare.pullDomainEvents();

        Money finalFare = Money.ofMinor(27_500, "INR");
        tripFare.finalizeFare(finalFare, LATER);

        assertThat(tripFare.getFareStatus()).isEqualTo(FareStatus.FINALIZED);
        assertThat(tripFare.getFinalFare()).isEqualTo(finalFare);
        assertThat(tripFare.getUpdatedAt()).isEqualTo(LATER);
        assertThat(tripFare.pullDomainEvents()).singleElement()
                    .isInstanceOf(FinalFareCalculated.class);
    }

    @Test
    void finalizingTwiceThrows() {
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        TripFare fare = TripFare.estimate(tripId, estimatedFare, NOW);

        Money finalFare = Money.ofMinor(27_500, "INR");
        fare.finalizeFare(finalFare, LATER);

        assertThatThrownBy(() -> fare.finalizeFare(Money.ofMinor(30_000, "INR"), LATER))
                .isInstanceOf(InvalidFareStateException.class);
    }

    @Test
    void pullDomainEventsClearsTheList() {
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        TripFare fare = TripFare.estimate(tripId, estimatedFare, NOW);
        assertThat(fare.pullDomainEvents()).hasSize(1);
        assertThat(fare.pullDomainEvents()).isEmpty();
    }

    @Test
    void rehydrateRaisesNoEvents() {
        TripFare tripFare = TripFare.rehydrate(FareId.newId(), tripId, 
                FareStatus.ESTIMATED, Money.ofMinor(25_000, "INR"), 
                null, NOW, NOW);
        assertThat(tripFare.pullDomainEvents()).isEmpty();
    }
}
