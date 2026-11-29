package com.example.bartexchangeai.cache;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RecommendationCacheConcurrencyTest {

    private static final List<RecommendationDto> VALUE =
            List.of(new RecommendationDto(1L, "Ноутбук", "Электроника", 0.9, "подходит"));

    @Test
    void hundredThreadsProduceSingleLoaderCall() throws Exception {
        RecommendationCache cache = new RecommendationCache(
                Caffeine.newBuilder()
                        .maximumSize(100)
                        .recordStats()
                        .expireAfter(RecommendationCache.ttlExpiry(Duration.ofMinutes(10), Duration.ofMinutes(2)))
                        .build(),
                true);
        AtomicInteger calls = new AtomicInteger();
        int threads = 100;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(16);
        List<Future<List<RecommendationDto>>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return cache.get(1L, () -> {
                        calls.incrementAndGet();
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                        }
                        return VALUE;
                    });
                }));
            }
            start.countDown();
            for (Future<List<RecommendationDto>> future : futures) {
                assertEquals(VALUE, future.get(10, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, calls.get(), "модель должна быть вызвана один раз на ключ");
    }
}
