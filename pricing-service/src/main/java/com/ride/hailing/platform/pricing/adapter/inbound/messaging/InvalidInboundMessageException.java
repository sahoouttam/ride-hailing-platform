package com.ride.hailing.platform.pricing.adapter.inbound.messaging;

public class InvalidInboundMessageException extends RuntimeException {

    public InvalidInboundMessageException(String message, Throwable cause) {
        super(message, cause);
    }

    public InvalidInboundMessageException(String message) {
        super(message);
    }
}