package com.ride.hailing.platform.payment.application.port.outbound;

public record GatewayDecision(boolean approved, String declineReason) {

    public GatewayDecision {
        if (approved && declineReason != null) {
            throw new IllegalArgumentException("Approved decision must not have a declineReason");
        }
    }

    public static GatewayDecision approve() {
        return new GatewayDecision(true, null);
    }

    public static GatewayDecision declined(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Decline reason must not be blank");
        }
        return new GatewayDecision(false, reason);
    }
}