package br.ong.sementesamanha.erp.modules.education.application.services;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptServiceTest {

    @Test
    void shouldBlockUserAfterMaxFailedAttemptsWithExponentialBackoffAndResetOnSuccess() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-23T05:00:00Z"));
        LoginAttemptService service = new LoginAttemptService(3, 10, 60, 300, clock);

        service.checkAllowed("educador", "10.0.0.1");
        service.recordFailure("educador", "10.0.0.1");
        service.recordFailure("educador", "10.0.0.1");
        service.checkAllowed("educador", "10.0.0.1");

        service.recordFailure("educador", "10.0.0.1");
        ResponseStatusException firstLock = assertThrows(
                ResponseStatusException.class,
                () -> service.checkAllowed("educador", "10.0.0.1")
        );
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, firstLock.getStatusCode());

        // Após 60s, desbloqueia; nova falha dobra o bloqueio para 120s
        clock.advance(Duration.ofSeconds(61));
        service.checkAllowed("educador", "10.0.0.1");
        service.recordFailure("educador", "10.0.0.1");

        clock.advance(Duration.ofSeconds(90));
        assertThrows(ResponseStatusException.class, () -> service.checkAllowed("educador", "10.0.0.1"));

        clock.advance(Duration.ofSeconds(31));
        service.checkAllowed("educador", "10.0.0.1");

        // Login bem-sucedido limpa o histórico de falhas
        service.recordSuccess("educador", "10.0.0.1");
        service.recordFailure("educador", "10.0.0.1");
        service.checkAllowed("educador", "10.0.0.1");
    }

    @Test
    void shouldBlockIpOnPasswordSprayingAcrossDifferentUsers() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-23T05:00:00Z"));
        LoginAttemptService service = new LoginAttemptService(5, 3, 60, 300, clock);

        service.recordFailure("user1", "203.0.113.10");
        service.recordFailure("user2", "203.0.113.10");
        service.recordFailure("user3", "203.0.113.10");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.checkAllowed("user4", "203.0.113.10")
        );
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
