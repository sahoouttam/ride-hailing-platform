package com.ride.hailing.platform.matching.adapter.inbound.streams;

public class InvalidInboundMessageException extends RuntimeException {

    public InvalidInboundMessageException(String message, Throwable cause) {
        super(message, cause);
    }

    public InvalidInboundMessageException(String message) {
        super(message);
    }
}