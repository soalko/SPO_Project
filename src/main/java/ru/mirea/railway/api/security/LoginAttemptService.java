package ru.mirea.railway.api.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ru.mirea.railway.api.common.TooManyRequestsException;
import ru.mirea.railway.api.config.SecurityProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Защита от перебора паролей: после N неудачных попыток входа с одного адреса
 * для одного логина вход блокируется на заданное время (ответ 429).
 */
@Service
public class LoginAttemptService {

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final Duration lockDuration;
    private final Clock clock;

    @Autowired
    public LoginAttemptService(SecurityProperties props) {
        this(props.maxLoginAttempts(), props.loginLockDuration(), Clock.systemUTC());
    }

    LoginAttemptService(int maxAttempts, Duration lockDuration, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    /** Бросает 429, если ключ сейчас заблокирован. */
    public void checkNotBlocked(String key) {
        Attempts a = attempts.get(key);
        if (a == null) {
            return;
        }
        Instant now = clock.instant();
        if (a.windowStart.plus(lockDuration).isBefore(now)) {
            attempts.remove(key);
            return;
        }
        if (a.count >= maxAttempts) {
            long retry = Duration.between(now, a.windowStart.plus(lockDuration)).toSeconds() + 1;
            throw new TooManyRequestsException(
                    "Слишком много неудачных попыток входа. Повторите через " + retry + " с", retry);
        }
    }

    public void onFailure(String key) {
        Instant now = clock.instant();
        attempts.compute(key, (k, a) -> {
            if (a == null || a.windowStart.plus(lockDuration).isBefore(now)) {
                return new Attempts(now, 1);
            }
            return new Attempts(a.windowStart, a.count + 1);
        });
    }

    public void onSuccess(String key) {
        attempts.remove(key);
    }

    private record Attempts(Instant windowStart, int count) {
    }
}
