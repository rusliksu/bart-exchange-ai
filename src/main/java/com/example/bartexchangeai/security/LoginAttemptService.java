package com.example.bartexchangeai.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Счётчик неудачных попыток входа. 5 неудач подряд блокируют логин на 15 минут.
 * Хранится в памяти процесса: перезапуск сбрасывает счётчики.
 */
@Component
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final Duration BLOCK_DURATION = Duration.ofMinutes(15);

    private final Clock clock;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public boolean isBlocked(String username) {
        Attempt attempt = attempts.get(key(username));
        return attempt != null
                && attempt.blockedUntil() != null
                && clock.instant().isBefore(attempt.blockedUntil());
    }

    public void recordFailure(String username) {
        attempts.compute(key(username), (key, previous) -> {
            Instant now = clock.instant();
            int failures = previous == null || expired(previous, now) ? 0 : previous.failures();
            int updated = failures + 1;
            Instant blockedUntil = updated >= MAX_FAILURES ? now.plus(BLOCK_DURATION) : null;
            return new Attempt(updated, blockedUntil);
        });
    }

    public void reset(String username) {
        attempts.remove(key(username));
    }

    private boolean expired(Attempt attempt, Instant now) {
        return attempt.blockedUntil() != null && !now.isBefore(attempt.blockedUntil());
    }

    private String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    record Attempt(int failures, Instant blockedUntil) {
    }
}
