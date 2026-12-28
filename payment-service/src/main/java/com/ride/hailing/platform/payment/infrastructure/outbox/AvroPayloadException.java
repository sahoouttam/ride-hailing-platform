package com.ride.hailing.platform.payment.infrastructure.outbox;

public class AvroPayloadException extends RuntimeException {

    public AvroPayloadException(String message, Throwable cause) {
        super(message, cause);
    }
}