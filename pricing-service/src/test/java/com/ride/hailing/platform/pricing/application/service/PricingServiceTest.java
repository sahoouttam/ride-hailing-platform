package com.ride.hailing.platform.pricing.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.pricing.application.fake.FakePricingEventPublisher;
import com.ride.hailing.platform.pricing.application.fake.FakeProcessedMessagePort;
import com.ride.hailing.platform.pricing.application.fake.FakeRateCardPort;
import com.ride.hailing.platform.pricing.application.fake.FakeTripFareRepository;
import com.ride.hailing.platform.pricing.domain.event.FareEstimated;
import com.ride.hailing.platform.pricing.domain.event.FinalFareCalculated;
import com.ride.hailing.platform.pricing.domain.exception.FareNotFoundException;
import com.ride.hailing.platform.pricing.domain.model.Distance;
import com.ride.hailing.platform.pricing.domain.model.FareCalculator;
import com.ride.hailing.platform.pricing.domain.model.FareStatus;
import com.ride.hailing.platform.pricing.domain.model.GeoPoint;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.domain.model.RateCard;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

public class PricingServiceTest {
    
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final GeoPoint MG_ROAD = new GeoPoint(12.9716, 77.5946);
    private static final GeoPoint KORAMANGALA = new GeoPoint(12.9352, 77.6245);

    private FakeTripFareRepository fakeTripFareRepository;
    private FakePricingEventPublisher fakePricingEventPublisher;
    private PricingService pricingService;
    private UUID tripId;

    @BeforeEach
    void setUp() {
        fakeTripFareRepository = new FakeTripFareRepository();
        fakePricingEventPublisher = new FakePricingEventPublisher();
        RateCard rateCard = new RateCard(
                Money.ofMinor(5000, "INR"),
                Money.ofMinor(1200, "INR"),
                Money.ofMinor(200, "INR"),
                Money.ofMinor(8000, "INR"),
                new BigDecimal("1.0"));
        pricingService = new PricingService(fakeTripFareRepository, fakePricingEventPublisher,
                new FakeProcessedMessagePort(), new FakeRateCardPort(rateCard),
                new FareCalculator(), Clock.fixed(NOW, ZoneOffset.UTC), 25.0);
        tripId = UUID.randomUUID();
    }

    @Test
    void estimateFareSavesAndPublishesFareEstimated() {
        pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD, KORAMANGALA));

        TripFare tripFare = fakeTripFareRepository.findByTripId(tripId).orElseThrow();
        assertThat(tripFare.getFareStatus()).isEqualTo(FareStatus.ESTIMATED);
        assertThat(tripFare.getEstimatedFare().getCurrency()).isEqualTo("INR");
        assertThat(tripFare.getEstimatedFare().getMinorUnits()).isGreaterThan(8_000);
        assertThat(fakeTripFareRepository.saveCount()).isEqualTo(1);
        assertThat(fakePricingEventPublisher.eventsOfType(FareEstimated.class)).hasSize(1);
    }

    @Test
    void estimateFareForZeroLengthRouteChargesMinimumFare() {
        pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD, MG_ROAD));

        assertThat(fakeTripFareRepository.findByTripId(tripId).orElseThrow().getEstimatedFare())
                .isEqualTo(Money.ofMinor(8_000, "INR"));
    }

    @Test
    void duplicateMessageIdIsSkipped() {
        UUID messageId = UUID.randomUUID();
        pricingService.estimateFare(messageId, tripId, List.of(MG_ROAD, KORAMANGALA));
        pricingService.estimateFare(messageId, tripId, List.of(MG_ROAD, KORAMANGALA));

        assertThat(fakeTripFareRepository.saveCount()).isEqualTo(1);
        assertThat(fakePricingEventPublisher.all()).hasSize(1);
    }

    @Test
    void secondEstimateForSameTripIsIgnored() {
        pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD, KORAMANGALA));
        pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD, KORAMANGALA));

        assertThat(fakeTripFareRepository.saveCount()).isEqualTo(1);
        assertThat(fakePricingEventPublisher.all()).hasSize(1);
    }

    @Test
    void estimateWithFewerThanTwoWaypointsThrows() {
        assertThatThrownBy(() -> pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(fakeTripFareRepository.saveCount()).isZero();
    }

    @Test
    void finalizeFareUsesActualDistanceAndDuration() {
        pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD, KORAMANGALA));
        pricingService.finalizeFare(UUID.randomUUID(), tripId, Distance.ofMeters(10_000), Duration.ofMinutes(20));

        TripFare saved = fakeTripFareRepository.findByTripId(tripId).orElseThrow();
        assertThat(saved.getFareStatus()).isEqualTo(FareStatus.FINALIZED);
        assertThat(saved.getFinalFare()).isEqualTo(Money.ofMinor(21_000, "INR"));
        assertThat(fakeTripFareRepository.saveCount()).isEqualTo(2);
        assertThat(fakePricingEventPublisher.eventsOfType(FinalFareCalculated.class)).hasSize(1);
    }

    @Test
    void finalizeFareForUnknownTripThrowsNotFound() {
        assertThatThrownBy(() -> pricingService.finalizeFare(
            UUID.randomUUID(), tripId, Distance.ofMeters(1_000), Duration.ofMinutes(5)))
                .isInstanceOf(FareNotFoundException.class);
    }

    @Test
    void finalizeFareTwiceWithDifferentMessageIdsIsNoOpTheSecondTime() {
        pricingService.estimateFare(UUID.randomUUID(), tripId, List.of(MG_ROAD, KORAMANGALA));
        pricingService.finalizeFare(UUID.randomUUID(), tripId, 
                Distance.ofMeters(10_000), Duration.ofMinutes(20));
        pricingService.finalizeFare(UUID.randomUUID(), tripId, 
                Distance.ofMeters(20_000), Duration.ofMinutes(40));
        
        assertThat(fakeTripFareRepository.saveCount()).isEqualTo(2);
        assertThat(fakeTripFareRepository.findByTripId(tripId).orElseThrow().getFinalFare())
            .isEqualTo(Money.ofMinor(21_000, "INR"));
        assertThat(fakePricingEventPublisher.eventsOfType(FinalFareCalculated.class)).hasSize(1);
    }

    @Test
    void duplicateFinalizeMessageIdIsSkipped() {
        UUID messageId1 = UUID.randomUUID();
        pricingService.estimateFare(messageId1, tripId, List.of(MG_ROAD, KORAMANGALA));

        UUID messageId2 = UUID.randomUUID();
        pricingService.finalizeFare(messageId2, tripId, 
                    Distance.ofMeters(10_000), Duration.ofMinutes(20));
        pricingService.finalizeFare(messageId2, tripId, 
                    Distance.ofMeters(10_000), Duration.ofMinutes(20));

        assertThat(fakeTripFareRepository.saveCount()).isEqualTo(2);
        assertThat(fakePricingEventPublisher.eventsOfType(FinalFareCalculated.class)).hasSize(1);
    }
}
