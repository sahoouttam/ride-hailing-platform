package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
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

import com.ride.hailing.platform.payment.domain.model.EntryType;
import com.ride.hailing.platform.payment.domain.model.LedgerAccount;
import com.ride.hailing.platform.payment.domain.model.LedgerEntry;
import com.ride.hailing.platform.payment.domain.model.LedgerTransaction;
import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentId;
import com.ride.hailing.platform.payment.domain.model.PaymentStatus;

@DataJpaTest
@Testcontainers(disabledWithoutDocker = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PaymentMapper.class, 
    PaymentRepositoryAdapter.class, 
    LedgerRepositoryAdapter.class})
public class PaymentPersistenceAdapterIntegrationTest {
    
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("payment_db")
            .withUsername("payment_user")
            .withPassword("payment_pass");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private PaymentRepositoryAdapter paymentRepositoryAdapter;

    @Autowired
    private LedgerRepositoryAdapter ledgerRepositoryAdapter;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    void saveAndReloadAuthorizedPaymentWithNullCapturedAmount() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-26T12:00:00Z");
        Money authorized = Money.ofMinor(2500L, "INR");

        Payment payment = Payment.authorize(tripId, paymentMethodId, authorized, now);
        paymentRepositoryAdapter.save(payment);
        testEntityManager.flush();
        testEntityManager.clear();

        Payment findPayment = paymentRepositoryAdapter
                        .findById(payment.getPaymentId()).orElseThrow();
        assertThat(findPayment.getTripId()).isEqualTo(tripId);
        assertThat(findPayment.getPaymentMethodId()).isEqualTo(paymentMethodId);
        assertThat(findPayment.getPaymentStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(findPayment.getAuthorizedAmount()).isEqualTo(authorized);
        assertThat(findPayment.getCapturedAmount()).isNull();;
        assertThat(findPayment.getVersion()).isEqualTo(payment.getVersion());
    }

    @Test
    void saveAndReloadCapturedPayment() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-26T12:00:00Z");
        Money authorized = Money.ofMinor(2500L, "INR");
        Money captured = Money.ofMinor(3000L, "INR");

        Payment payment = Payment.authorize(tripId, paymentMethodId, authorized, now);
        paymentRepositoryAdapter.save(payment);

        payment.capture(captured, now.plusSeconds(10));
        paymentRepositoryAdapter.save(payment);
        testEntityManager.flush();
        testEntityManager.clear();

        Payment findPayment = paymentRepositoryAdapter
                        .findById(payment.getPaymentId()).orElseThrow();
        assertThat(findPayment.getPaymentStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(findPayment.getAuthorizedAmount()).isEqualTo(authorized);
        assertThat(findPayment.getCapturedAmount()).isEqualTo(captured);
        assertThat(findPayment.getUpdatedAt()).isEqualTo(now.plusSeconds(10));
    }

    @Test
    void saveAndReloadBalancedLedgerTransactionWithTwoEntries() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID transactionId = UUID.randomUUID();
        Instant postedAt = Instant.parse("2026-12-26T12:10:00Z");
        Money amount = Money.ofMinor(2500L, "INR");

        Payment payment = Payment.authorize(tripId, paymentMethodId, amount, postedAt);
        paymentRepositoryAdapter.save(payment);
        
        LedgerTransaction transaction = new LedgerTransaction(
            transactionId, PaymentId.of(paymentId),List.of(
                new LedgerEntry(UUID.randomUUID(), LedgerAccount.PSP_CLEARING, EntryType.DEBIT, amount),
                new LedgerEntry(UUID.randomUUID(), LedgerAccount.PLATFORM_REVENUE, EntryType.CREDIT, amount)),
            postedAt);

        ledgerRepositoryAdapter.save(transaction);
        testEntityManager.flush();
        testEntityManager.clear();

        LedgerTransactionJpaEntity persisted = testEntityManager.find(
                    LedgerTransactionJpaEntity.class, transaction);
        assertThat(persisted.getPaymentId()).isEqualTo(payment.getPaymentId().value());
        assertThat(persisted.getEntries()).hasSize(2);
        assertThat(persisted.getEntries())
                .extracting(LedgerEntryJpaEntity::getEntryType)
                .containsExactlyInAnyOrder(EntryType.DEBIT, EntryType.CREDIT);
    }

    @Test
    void saveIncrementsOptimisticLockVersionOnUpdate() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(2500L, "INR");
        Instant now = Instant.parse("2026-12-26T12:00:00Z");

        Payment payment = Payment.authorize(tripId, paymentMethodId, amount, now);
        paymentRepositoryAdapter.save(payment);
        testEntityManager.flush();
        testEntityManager.clear();
        long initialVersion = testEntityManager
            .find(PaymentJpaEntity.class, payment.getPaymentId().value()).getVersion();

        payment.voidAuthorization(now.plusSeconds(5));
        paymentRepositoryAdapter.save(payment);
        testEntityManager.flush();
        testEntityManager.clear();

        PaymentJpaEntity updated = testEntityManager
            .find(PaymentJpaEntity.class, payment.getPaymentId().value());
        assertThat(updated.getVersion()).isGreaterThan(initialVersion);
        assertThat(updated.getPaymentStatus()).isEqualTo(PaymentStatus.VOIDED);
    }
}
