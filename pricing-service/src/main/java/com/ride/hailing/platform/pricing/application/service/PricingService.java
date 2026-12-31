package com.ride.hailing.platform.pricing.application.service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.ride.hailing.platform.pricing.application.port.inbound.PricingUseCase;
import com.ride.hailing.platform.pricing.application.port.outbound.PricingEventPublisherPort;
import com.ride.hailing.platform.pricing.application.port.outbound.ProcessedMessagePort;
import com.ride.hailing.platform.pricing.application.port.outbound.RateCardPort;
import com.ride.hailing.platform.pricing.application.port.outbound.TripFareRepositoryPort;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;
import com.ride.hailing.platform.pricing.domain.exception.FareNotFoundException;
import com.ride.hailing.platform.pricing.domain.model.Distance;
import com.ride.hailing.platform.pricing.domain.model.FareCalculator;
import com.ride.hailing.platform.pricing.domain.model.FareStatus;
import com.ride.hailing.platform.pricing.domain.model.GeoPoint;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.domain.model.RateCard;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class PricingService implements PricingUseCase {

    private final TripFareRepositoryPort tripFareRepositoryPort;
    private final PricingEventPublisherPort pricingEventPublisherPort;
    private final ProcessedMessagePort processedMessagePort;
    private final RateCardPort rateCardPort;
    private final FareCalculator fareCalculator;
    private final Clock clock;
    private final double averageSpeedKmh;

    public PricingService(TripFareRepositoryPort tripFareRepositoryPort,
                        PricingEventPublisherPort pricingEventPublisherPort, 
                        ProcessedMessagePort processedMessagePort,
                        RateCardPort rateCardPort, FareCalculator fareCalculator, 
                        Clock clock, 
                        @Value("${pricing.estimate.average-speed-kmh:25}") double averageSpeedKmh) {
        
        if (averageSpeedKmh <= 0) {
            throw new IllegalArgumentException("averageSpeedKmh must be positive");
        }
        
                            this.tripFareRepositoryPort = tripFareRepositoryPort;
        this.pricingEventPublisherPort = pricingEventPublisherPort;
        this.processedMessagePort = processedMessagePort;
        this.rateCardPort = rateCardPort;
        this.fareCalculator = fareCalculator;
        this.clock = clock;
        this.averageSpeedKmh = averageSpeedKmh;
    }

    @Override
    public void estimateFare(UUID messageId, UUID tripId, List<GeoPoint> waypoints) {
        if (!processedMessagePort.markProcessed(messageId)) {
            log.info("Skipping duplicate message {} for trip {}", messageId, tripId);
            return;
        }
        if (tripFareRepositoryPort.findByTripId(tripId).isPresent()) {
            log.info("Fare already estimated for trip {}, ignoring", tripId);
            return;
        }
        if (waypoints == null || waypoints.size() < 2) {
            throw new IllegalArgumentException("At least two waypoints are required to estimate a fare");
        }
        Distance distance = routeDistance(waypoints);
        Duration duration = estimateDuration(distance);
        RateCard rateCard = rateCardPort.current();
        Money estimate = fareCalculator.calculate(rateCard, distance, duration);

        TripFare tripFare = TripFare.estimate(tripId, estimate, clock.instant());
        saveAndPublish(tripFare);
        log.info("Estimated fare {} for trip {} ({} over {})", estimate, tripId, distance, duration);
    }

    @Override
    public void finalizeFare(UUID messageId, UUID tripId, Distance actualDistance, Duration actualDuration) {
        if (!processedMessagePort.markProcessed(messageId)) {
            log.info("Skipping duplicate message {} for trip {}", messageId, tripId);
            return;
        }
        TripFare tripFare = tripFareRepositoryPort.findByTripId(tripId)
                .orElseThrow(() -> new FareNotFoundException(tripId));
        if (tripFare.getFareStatus() == FareStatus.FINALIZED) {
            log.info("Fare for trip {} already finalized, ignoring", tripId);
            return;
        }
        RateCard rateCard = rateCardPort.current();
        Money finalFare = fareCalculator.calculate(rateCard, actualDistance, actualDuration);
        tripFare.finalizeFare(finalFare, clock.instant());
        saveAndPublish(tripFare);
        log.info("Finalized fare {} for trip {}", finalFare, tripId);
    }
    
    private Distance routeDistance(List<GeoPoint> waypoints) {
        Distance total = Distance.ofMeters(0);
        for (int i = 1; i < waypoints.size(); i++) {
            GeoPoint from = waypoints.get(i - 1);
            GeoPoint to = waypoints.get(i);
            Distance distance = Distance.haversine(
                from.latitude(), from.longitude(), to.latitude(), to.longitude());
            total = total.plus(distance);
        }
        return total;
    }

    private Duration estimateDuration(Distance distance) {
        double hours = distance.kilometers().doubleValue() / averageSpeedKmh;
        return Duration.ofSeconds(Math.round(hours * 3600));
    }

    public void saveAndPublish(TripFare tripFare) {
        tripFareRepositoryPort.save(tripFare);
        List<PricingEvent> events = tripFare.pullDomainEvents();
        if (!events.isEmpty()) {
            pricingEventPublisherPort.publish(events);
        }
    }
}
