package com.example.bartexchangeai.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-30T10:00:00Z"));
    private final LoginAttemptService service = new LoginAttemptService(clock);

    @Test
    void fourFailuresDoNotBlock() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("alice");
        }
        assertFalse(service.isBlocked("alice"));
    }

    @Test
    void fifthFailureBlocks() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("alice");
        }
        assertTrue(service.isBlocked("alice"));
    }

    @Test
    void successfulLoginResetsCounter() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("alice");
        }
        service.reset("alice");
        service.recordFailure("alice");

        assertFalse(service.isBlocked("alice"));
    }

    @Test
    void blockExpiresAfterFifteenMinutes() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("alice");
        }
        assertTrue(service.isBlocked("alice"));

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));
        assertFalse(service.isBlocked("alice"));
    }

    @Test
    void usernameIsCaseInsensitive() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("Alice");
        }
        assertTrue(service.isBlocked("alice"));
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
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
            return instant;
        }
    }
}
