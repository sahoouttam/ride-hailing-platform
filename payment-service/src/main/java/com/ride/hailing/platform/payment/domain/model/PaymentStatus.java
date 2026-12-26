package com.ride.hailing.platform.payment.domain.model;

public enum PaymentStatus {
    AUTHORIZED,
    CAPTURED,
    VOIDED,
    FAILED;

    public boolean isTerminal() {
        return this == CAPTURED || this == VOIDED || this == FAILED;
    }

    public boolean canTransitionTo(PaymentStatus target) {
        return switch (this) {
            case AUTHORIZED -> target == CAPTURED || target == VOIDED || target == FAILED;
            case CAPTURED, VOIDED, FAILED -> false;
        };
    }
}