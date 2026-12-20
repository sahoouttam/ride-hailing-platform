package com.ride.hailing.platform.trip.application.port.inbound;

import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;

public interface TripSagaUseCase {
    
    void onFareEstimated(UUID messageId, TripId tripId, Money fare);

    void onPaymentAuthorized(UUID messageId, TripId tripId, UUID authorizationId);

    void onPaymentFailed(UUID messageId, TripId tripId, String reason);

    void onDriverReserved(UUID messageId, TripId tripId, UUID driverId);

    void onDriverAccepted(UUID messageId, TripId tripId);

    void onDriverRejectedOrTimedOut(UUID messageId, TripId tripId, String reason);

    void onDriverStartedTrip(UUID messageId, TripId tripId);

    void onFinalFareCalculated(UUID messageId, TripId tripId, Money fare);

    void onPaymentCaptured(UUID messageId, TripId tripId, Money capturedAmount);
}
