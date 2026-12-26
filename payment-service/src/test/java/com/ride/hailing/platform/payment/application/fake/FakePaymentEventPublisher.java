package com.ride.hailing.platform.payment.application.fake;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import com.ride.hailing.platform.payment.application.port.outbound.PaymentEventPublisherPort;
import com.ride.hailing.platform.payment.domain.event.PaymentEvent;

public class FakePaymentEventPublisher implements PaymentEventPublisherPort {

    private final List<PaymentEvent> events = new ArrayList<>();

    @Override
    public void publish(List<PaymentEvent> paymentEvents) {
        events.addAll(paymentEvents);
    }

    public <T extends PaymentEvent> List<T> eventsOfType(Class<T> type) {
        return events.stream()
                    .filter(type::isInstance)
                    .map(type::cast)
                    .collect(Collectors.toList());
    }
    
    public List<PaymentEvent> all() {
        return Collections.unmodifiableList(events);
    }

    public void clear() {
        events.clear();
    }
}