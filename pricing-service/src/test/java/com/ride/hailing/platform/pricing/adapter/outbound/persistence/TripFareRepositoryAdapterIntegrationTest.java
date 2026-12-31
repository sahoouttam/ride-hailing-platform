package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.ride.hailing.platform.pricing.domain.model.FareStatus;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TripFareRepositoryAdapter.class, TripFareMapper.class})
@Testcontainers(disabledWithoutDocker = true)
public class TripFareRepositoryAdapterIntegrationTest {
    
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-28T10:30:00Z");

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private TripFareRepositoryAdapter tripFareRepositoryAdapter;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    void savesAndLoadsEstimatedFare() {
        UUID tripId = UUID.randomUUID();
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        tripFareRepositoryAdapter.save(TripFare.estimate(tripId, estimatedFare, NOW));
        testEntityManager.flush();
        testEntityManager.clear();

        TripFare tripFare = tripFareRepositoryAdapter.findByTripId(tripId).orElseThrow();
        assertThat(tripFare.getFareStatus()).isEqualTo(FareStatus.ESTIMATED);
        assertThat(tripFare.getEstimatedFare()).isEqualTo(estimatedFare);
        assertThat(tripFare.getFinalFare()).isNull();
        assertThat(tripFare.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void updatesFareToFinalized() {
        UUID tripId = UUID.randomUUID();
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        Money finalFare = Money.ofMinor(27_500, "INR");
        tripFareRepositoryAdapter.save(TripFare.estimate(tripId, estimatedFare, NOW));
        testEntityManager.flush();
        testEntityManager.clear();

        TripFare findtripFare = tripFareRepositoryAdapter.findByTripId(tripId).orElseThrow();
        findtripFare.finalizeFare(finalFare, LATER);

        TripFare tripFare = tripFareRepositoryAdapter.findByTripId(tripId).orElseThrow();
        assertThat(tripFare.getFareStatus()).isEqualTo(FareStatus.FINALIZED);
        assertThat(tripFare.getEstimatedFare()).isEqualTo(estimatedFare);
        assertThat(tripFare.getFinalFare()).isEqualTo(finalFare);
        assertThat(tripFare.getFinalFare()).isNull();
        assertThat(tripFare.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void unknownTripReturnsEmpty() {
        assertThat(tripFareRepositoryAdapter.findByTripId(UUID.randomUUID())).isEmpty();
    }
}
