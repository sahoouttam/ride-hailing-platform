package com.ride.hailing.platform.matching.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.ride.hailing.platform.matching.application.port.inbound.MatchingUseCase;
import com.ride.hailing.platform.matching.application.port.outbound.DriverLocationPort;
import com.ride.hailing.platform.matching.application.port.outbound.ExclusionPort;
import com.ride.hailing.platform.matching.application.port.outbound.MatchResultPublisherPort;
import com.ride.hailing.platform.matching.application.port.outbound.PendingMatchPort;
import com.ride.hailing.platform.matching.application.port.outbound.ProcessedMessagePort;
import com.ride.hailing.platform.matching.application.port.outbound.ReservationPort;
import com.ride.hailing.platform.matching.domain.event.DriverReserved;
import com.ride.hailing.platform.matching.domain.event.MatchFailed;
import com.ride.hailing.platform.matching.domain.model.DriverLocation;
import com.ride.hailing.platform.matching.domain.model.GeoPoint;
import com.ride.hailing.platform.matching.domain.model.MatchCandidate;
import com.ride.hailing.platform.matching.domain.model.MatchPolicy;
import com.ride.hailing.platform.matching.domain.model.PendingMatch;
import com.ride.hailing.platform.matching.domain.model.Reservation;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MatchingService implements MatchingUseCase {
    
    private static final String NO_DRIVER_AVAILABLE = "NO_DRIVER_AVAILABLE";

    private final DriverLocationPort driverLocationPort;
    private final ReservationPort reservationPort;
    private final ExclusionPort exclusionPort;
    private final PendingMatchPort pendingMatchPort;
    private final ProcessedMessagePort processedMessagePort;
    private final MatchResultPublisherPort matchResultPublisherPort;
    private final MatchPolicy matchPolicy;
    private final Clock clock;
    private final Duration matchTimeout;

    public MatchingService(DriverLocationPort driverLocationPort,
                           ReservationPort reservationPort,
                           ExclusionPort exclusionPort,
                           PendingMatchPort pendingMatchPort,
                           ProcessedMessagePort processedMessagePort,
                           MatchResultPublisherPort matchResultPublisherPort,
                           MatchPolicy matchPolicy,
                           Clock clock,
                           long matchTimeoutSeconds) {
        this.driverLocationPort = Objects.requireNonNull(driverLocationPort);
        this.reservationPort = Objects.requireNonNull(reservationPort);
        this.exclusionPort = Objects.requireNonNull(exclusionPort);
        this.pendingMatchPort = Objects.requireNonNull(pendingMatchPort);
        this.processedMessagePort = Objects.requireNonNull(processedMessagePort);
        this.matchResultPublisherPort = Objects.requireNonNull(matchResultPublisherPort);
        this.matchPolicy = Objects.requireNonNull(matchPolicy);
        this.clock = Objects.requireNonNull(clock);
        if (matchTimeoutSeconds <= 0) {
            throw new IllegalArgumentException("matchTimeoutSeconds must be positive");
        }
        this.matchTimeout = Duration.ofSeconds(matchTimeoutSeconds);
    }
    
    @Override
    public void updateDriverLocation(UUID driverId, GeoPoint position, Instant observedAt) {
        driverLocationPort.save(new DriverLocation(driverId, position, observedAt));
    }

    @Override
    public void requestMatch(UUID commandId, UUID tripId, GeoPoint pickup) {
        if (!processedMessagePort.markProcessed(commandId)) {
            log.info("Skipping duplicate command {} for trip {}", commandId, tripId);
            return;
        }
        if (reservationPort.findByTripId(tripId).isPresent() 
                    || pendingMatchPort.findByTripId(tripId).isPresent()) {
            log.info("Trip {} is already matched or waiting for a match, ignoring request", tripId);
            return;
        }

        Instant now = clock.instant();
        if (!tryReserve(tripId, pickup, now)) {
            pendingMatchPort.save(new PendingMatch(tripId, pickup, now));
            log.info("No driver available for trip {} yet, will retry", tripId);
        }
    }

    @Override
    public void releaseReservation(UUID commandId, UUID tripId, UUID driverId) {
        if (!processedMessagePort.markProcessed(commandId)) {
            log.info("Skipping duplicate command {} for trip {}", commandId, tripId);
            return;
        }
        reservationPort.findByTripId(tripId)
                .filter(reservation -> reservation.driverId().equals(driverId))
                .ifPresent(reservationPort::delete);
        exclusionPort.exclude(tripId, driverId);
        log.info("Released driver {} for trip {} and excluded them from re-matching", driverId, tripId);
    }

    @Override
    public void completeTrip(UUID messageId, UUID tripId, UUID driverId) {
        if (!processedMessagePort.markProcessed(messageId)) {
            log.info("Skipping duplicate message {} for trip {}", messageId, tripId);
            return;
        }
        reservationPort.findByTripId(tripId)
                .filter(reservation -> reservation.driverId().equals(driverId))
                .ifPresent(reservationPort::delete);
        exclusionPort.clear(tripId);
        log.info("Trip {} ended, driver {} is free", tripId, driverId);
    }

    @Override
    public void retryPendingMatches() {
        Instant now = clock.instant();
        for (PendingMatch pendingMatch : pendingMatchPort.findAll()) {
            if (tryReserve(pendingMatch.tripId(), pendingMatch.pickup(), now)) {
                pendingMatchPort.delete(pendingMatch.tripId());
            } else if (pendingMatch.hasTimedOut(now, matchTimeout)) {
                pendingMatchPort.delete(pendingMatch.tripId());
                exclusionPort.clear(pendingMatch.tripId());
                matchResultPublisherPort.publish(new MatchFailed(
                        pendingMatch.tripId(), NO_DRIVER_AVAILABLE, now));
                log.info("Match for trip {} timed out", pendingMatch.tripId());
            }
        }
    }
    
    private boolean tryReserve(UUID tripId, GeoPoint pickup, Instant now) {
        Set<UUID> excluded = exclusionPort.excludedDrivers(tripId);
        Optional<MatchCandidate> candidate = matchPolicy.selectNearest(pickup, 
                    driverLocationPort.findAll(), 
                    driverId -> !excluded.contains(driverId) 
                            && reservationPort.findByDriverId(driverId).isEmpty(), 
                    now);
        if (candidate.isEmpty()) return false;

        UUID driverId = candidate.get().driver().driverId();
        reservationPort.save(new Reservation(tripId, driverId, now));
        matchResultPublisherPort.publish(new DriverReserved(tripId, driverId, now));
        log.info("Reserved driver {} for trip {} ({} away)", driverId, tripId, candidate.get().distance());
        return true;
    }
}
