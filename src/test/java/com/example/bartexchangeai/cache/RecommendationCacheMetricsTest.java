package com.example.bartexchangeai.cache;

import com.example.bartexchangeai.config.RecommendationCacheConfig;
import com.example.bartexchangeai.config.RecommendationCacheProperties;
import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RecommendationCacheMetricsTest {

    private static final List<RecommendationDto> VALUE =
            List.of(new RecommendationDto(1L, "Ноутбук", "Электроника", 0.9, "подходит"));

    @Test
    void hitsAndMissesAreRegisteredInMicrometer() {
        MeterRegistry registry = new SimpleMeterRegistry();
        RecommendationCacheProperties properties = new RecommendationCacheProperties(
                true, Duration.ofMinutes(10), Duration.ofMinutes(2), 100);
        RecommendationCache cache = new RecommendationCacheConfig().recommendationCache(properties, registry);
        AtomicInteger calls = new AtomicInteger();

        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });
        cache.get(1L, () -> {
            calls.incrementAndGet();
            return VALUE;
        });

        assertEquals(1, calls.get());
        assertNotNull(registry.find("cache.gets")
                .tags("cache", "recommendations-ai", "result", "hit")
                .functionCounter());
        assertNotNull(registry.find("cache.gets")
                .tags("cache", "recommendations-ai", "result", "miss")
                .functionCounter());
    }

    @Test
    void disabledCacheRegistersNoTraffic() {
        MeterRegistry registry = new SimpleMeterRegistry();
        RecommendationCacheProperties properties = new RecommendationCacheProperties(
                false, Duration.ofMinutes(10), Duration.ofMinutes(2), 100);
        RecommendationCache cache = new RecommendationCacheConfig().recommendationCache(properties, registry);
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
        assertEquals(0.0, registry.find("cache.gets")
                .tags("cache", "recommendations-ai", "result", "hit")
                .functionCounter() == null ? -1.0
                : registry.find("cache.gets")
                        .tags("cache", "recommendations-ai", "result", "hit")
                        .functionCounter().count());
    }
}
