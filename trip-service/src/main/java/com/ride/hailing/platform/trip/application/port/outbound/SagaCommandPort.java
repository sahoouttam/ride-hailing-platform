package com.ride.hailing.platform.trip.application.port.outbound;

import java.util.List;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;

public interface  SagaCommandPort {
    
    void authorizePayment(TripId tripId, UUID paymentMethodId, Money amount);

    void capturePayment(TripId tripId, UUID authorizationId, Money amount);

    void voidAuthorization(TripId tripId, UUID authorizationId);

    void requestMatch(TripId tripId, List<Waypoint> waypoints);

    void releaseReservation(TripId tripId, UUID driverId);
}
