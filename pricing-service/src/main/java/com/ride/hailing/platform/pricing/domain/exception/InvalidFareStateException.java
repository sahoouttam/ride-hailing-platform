package com.ride.hailing.platform.pricing.domain.exception;

import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.model.FareStatus;

public class InvalidFareStateException extends RuntimeException {

    public InvalidFareStateException(UUID tripId, FareStatus status) {
        super("Fare for trip " + tripId + " is " + status + " and cannot be finalized");
    }
}