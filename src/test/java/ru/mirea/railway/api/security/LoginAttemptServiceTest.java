package ru.mirea.railway.api.security;

import org.junit.jupiter.api.Test;
import ru.mirea.railway.api.common.TooManyRequestsException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Защита от перебора паролей. */
class LoginAttemptServiceTest {

    private static final String KEY = "127.0.0.1|user@mail.ru";

    @Test
    void blocksAfterMaxFailuresAndUnblocksAfterLockDuration() {
        MutableClock clock = new MutableClock();
        LoginAttemptService service = new LoginAttemptService(3, Duration.ofMinutes(15), clock);
        for (int i = 0; i < 3; i++) {
            service.checkNotBlocked(KEY);
            service.onFailure(KEY);
        }
        assertThatThrownBy(() -> service.checkNotBlocked(KEY)).isInstanceOf(TooManyRequestsException.class);
        clock.advance(Duration.ofMinutes(16));
        assertThatCode(() -> service.checkNotBlocked(KEY)).doesNotThrowAnyException();
    }

    @Test
    void successResetsCounter() {
        LoginAttemptService service = new LoginAttemptService(2, Duration.ofMinutes(15), new MutableClock());
        service.onFailure(KEY);
        service.onSuccess(KEY);
        service.onFailure(KEY);
        assertThatCode(() -> service.checkNotBlocked(KEY)).doesNotThrowAnyException();
    }

    /** Часы, которые тест может перевести вперёд. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-11-01T10:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
