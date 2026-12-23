package com.ride.hailing.platform.trip.infrastructure.outbox;

public class AvroPayloadException extends RuntimeException {

    public AvroPayloadException(String message, Throwable cause) {
        super(message, cause);
    }
}