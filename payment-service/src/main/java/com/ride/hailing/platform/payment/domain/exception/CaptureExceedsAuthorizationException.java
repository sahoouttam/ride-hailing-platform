package com.ride.hailing.platform.payment.domain.exception;

import com.ride.hailing.platform.payment.domain.model.Money;

public class CaptureExceedsAuthorizationException extends RuntimeException {
    public CaptureExceedsAuthorizationException(Money authorizedAmount, Money requestedAmount) {
        super("Capture amount " + requestedAmount + " exceeds 120% of authorized amount " + authorizedAmount);
    }
}