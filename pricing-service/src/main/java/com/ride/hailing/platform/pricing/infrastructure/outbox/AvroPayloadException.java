package com.ride.hailing.platform.pricing.infrastructure.outbox;

public class AvroPayloadException extends RuntimeException {

    public AvroPayloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
