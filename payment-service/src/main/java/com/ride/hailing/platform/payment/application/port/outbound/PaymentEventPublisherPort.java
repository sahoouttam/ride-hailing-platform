package com.ride.hailing.platform.payment.application.port.outbound;

import java.util.List;

import com.ride.hailing.platform.payment.domain.event.PaymentEvent;

public interface PaymentEventPublisherPort {
    
    void publish(List<PaymentEvent> paymentEvents);
}