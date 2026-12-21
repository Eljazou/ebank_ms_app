package com.example.creditservice;

import com.example.creditservice.domain.Channel;
import com.example.creditservice.domain.CreditRequest;
import com.example.creditservice.domain.CreditStatus;
import com.example.creditservice.domain.Owner;
import com.example.creditservice.repository.CreditRequestRepository;
import com.example.creditservice.service.CreditRequestService;
import com.example.creditservice.service.CreditStats;
import com.example.creditservice.service.ReferenceGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {"eureka.client.enabled=false", "spring.cloud.discovery.enabled=false"})
class CreditRequestServiceTest {

    @Autowired
    CreditRequestRepository repository;

    private MutableClock clock;
    private CreditRequestService service;
    private final Owner owner = new Owner("u-1", "client1", "Sara Alaoui");

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-01T09:00:00Z"));
        service = new CreditRequestService(repository, new ReferenceGenerator(clock), clock);
    }

    @Test
    void statsCountStatusesAndAverageDecisionDelayWithinThePeriod() {
        CreditRequest a = service.submit(owner, new BigDecimal("10000"), 12, Channel.ANGULAR);
        CreditRequest b = service.submit(owner, new BigDecimal("20000"), 24, Channel.TELEGRAM);
        service.submit(owner, new BigDecimal("30000"), 36, Channel.TELEGRAM);

        clock.advance(Duration.ofHours(2));
        service.decide(a.getReference(), CreditStatus.ACCEPTEE, "OK", "conseiller");
        clock.advance(Duration.ofHours(2));
        service.decide(b.getReference(), CreditStatus.REFUSEE, "KO", "conseiller");

        CreditStats stats = service.stats(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1));
        assertThat(stats.pending()).isEqualTo(1);
        assertThat(stats.accepted()).isEqualTo(1);
        assertThat(stats.refused()).isEqualTo(1);
        assertThat(stats.averageDecisionHours()).isEqualTo(3.0);
        assertThat(stats.byChannel().get(Channel.TELEGRAM)).isEqualTo(2);

        CreditStats otherPeriod = service.stats(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        assertThat(otherPeriod.total()).isZero();
        assertThat(otherPeriod.averageDecisionHours()).isNull();
    }

    /** Horloge réglable pour tester les délais sans attendre. */
    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
