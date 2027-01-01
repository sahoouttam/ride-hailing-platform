package com.ride.hailing.platform.matching.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

public class PendingMatchTest {
    
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private final PendingMatch pendingMatch = new PendingMatch(
            UUID.randomUUID(), new GeoPoint(12.9716, 77.5946), NOW);

    @Test
    void notTimedOutBeforeTheTimeout() {
        assertThat(pendingMatch.hasTimedOut(NOW.plusSeconds(59), TIMEOUT)).isFalse();
    }

    @Test
    void timedOutExactlyAtTheTimeout() {
        assertThat(pendingMatch.hasTimedOut(NOW.plusSeconds(60), TIMEOUT)).isTrue();
    }

    @Test
    void timedOutAfterTheTimeout() {
        assertThat(pendingMatch.hasTimedOut(NOW.plusSeconds(120), TIMEOUT)).isTrue();
    }
}
