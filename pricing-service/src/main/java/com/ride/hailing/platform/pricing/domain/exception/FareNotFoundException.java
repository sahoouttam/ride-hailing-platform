package com.ride.hailing.platform.pricing.domain.exception;

import java.util.UUID;

public class FareNotFoundException extends RuntimeException {

    public FareNotFoundException(UUID tripId) {
        super("No fare found for trip " + tripId);
    }
}