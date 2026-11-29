package com.example.bartexchangeai.cache;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RecommendationCacheTest {

    private static final List<RecommendationDto> VALUE =
            List.of(new RecommendationDto(1L, "Ноутбук", "Электроника", 0.9, "подходит"));

    private FakeTicker ticker;
    private Cache<Long, List<RecommendationDto>> caffeine;
    private RecommendationCache cache;

    private void newCache(boolean enabled) {
        ticker = new FakeTicker();
        caffeine = Caffeine.newBuilder()
                .maximumSize(100)
                .recordStats()
                .ticker(ticker)
                .expireAfter(RecommendationCache.ttlExpiry(Duration.ofMinutes(10), Duration.ofMinutes(2)))
                .build();
        cache = new RecommendationCache(caffeine, enabled);
    }

    @Test
    void hitDoesNotCallLoader() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();

        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        List<RecommendationDto> second = cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        assertEquals(1, calls.get());
        assertEquals(VALUE, second);
        assertEquals(1, cache.stats().hitCount());
    }

    @Test
    void fullResultLivesTenMinutes() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();

        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        ticker.advance(Duration.ofMinutes(9));
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        assertEquals(1, calls.get());

        ticker.advance(Duration.ofMinutes(2));
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        assertEquals(2, calls.get());
    }

    @Test
    void emptyResultLivesTwoMinutes() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();

        cache.get(1L, () -> {
            calls.incrementAndGet();
            return List.of();
        });
        ticker.advance(Duration.ofMinutes(1));
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return List.of();
        });
        assertEquals(1, calls.get());

        ticker.advance(Duration.ofMinutes(2));
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return List.of();
        });
        assertEquals(2, calls.get());
    }

    @Test
    void disabledCallsLoaderEveryTime() {
        newCache(false);
        AtomicInteger calls = new AtomicInteger();

        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        assertEquals(2, calls.get());
        assertEquals(0, cache.stats().requestCount());
        assertEquals(0, caffeine.estimatedSize());
    }

    @Test
    void loaderFailureIsNotCached() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> cache.get(1L, () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("модель недоступна");
        }));
        assertFalse(caffeine.asMap().containsKey(1L));

        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        assertEquals(2, calls.get());
    }

    @Test
    void differentUsersAreIsolated() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();
        List<RecommendationDto> firstUser = List.of(
                new RecommendationDto(1L, "Ноутбук", "Электроника", 0.9, "для первого"));
        List<RecommendationDto> secondUser = List.of(
                new RecommendationDto(2L, "Велосипед", "Спорт", 0.8, "для второго"));

        List<RecommendationDto> a = cache.get(1L, () -> {
            calls.incrementAndGet();
            return firstUser;
        });
        List<RecommendationDto> b = cache.get(2L, () -> {
            calls.incrementAndGet();
            return secondUser;
        });

        assertEquals(firstUser, a);
        assertEquals(secondUser, b);
        assertEquals(2, calls.get());
    }

    @Test
    void invalidateRemovesOnlyThatKey() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        cache.get(2L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        cache.invalidate(1L);
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        cache.get(2L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        assertEquals(3, calls.get());
    }

    @Test
    void invalidateAllClearsEveryEntry() {
        newCache(true);
        AtomicInteger calls = new AtomicInteger();
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        cache.get(2L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        cache.invalidateAll();
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        cache.get(2L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        assertEquals(4, calls.get());
    }

    private static final class FakeTicker implements Ticker {

        private long nanos;

        @Override
        public long read() {
            return nanos;
        }

        void advance(Duration duration) {
            nanos += duration.toNanos();
        }
    }
}
