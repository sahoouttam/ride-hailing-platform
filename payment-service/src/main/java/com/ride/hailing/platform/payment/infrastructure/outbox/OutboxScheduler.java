package com.ride.hailing.platform.payment.infrastructure.outbox;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OutboxScheduler {
    
    private final OutboxPublisherService outboxPublisherService;

    public OutboxScheduler(OutboxPublisherService outboxPublisherService) {
        this.outboxPublisherService = outboxPublisherService;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-interval-ms}")
    public void poll() {
        outboxPublisherService.publishPending();
    }    
}
