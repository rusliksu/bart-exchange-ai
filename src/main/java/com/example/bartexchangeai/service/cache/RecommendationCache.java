package com.example.bartexchangeai.service.cache;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

@Slf4j
public class RecommendationCache {

    private final Cache<Long, List<RecommendationDto>> cache;
    private final boolean enabled;

    public RecommendationCache(Cache<Long, List<RecommendationDto>> cache, boolean enabled) {
        this.cache = cache;
        this.enabled = enabled;
    }

    public List<RecommendationDto> get(Long userId, Supplier<List<RecommendationDto>> loader) {
        if (!enabled) {
            return loader.get();
        }
        return cache.get(userId, key -> {
            log.debug("recommendations cache: загрузка ответа модели");
            return loader.get();
        });
    }

    public void invalidate(Long userId) {
        if (!enabled) {
            return;
        }
        cache.invalidate(userId);
        log.info("recommendations cache: инвалидация записи пользователя");
    }

    public void invalidateAll() {
        if (!enabled) {
            return;
        }
        cache.invalidateAll();
        log.info("recommendations cache: полная инвалидация");
    }

    public CacheStats stats() {
        return cache.stats();
    }

    public boolean enabled() {
        return enabled;
    }

    public static Expiry<Long, List<RecommendationDto>> ttlExpiry(Duration ttl, Duration emptyTtl) {
        long normalNanos = ttl.toNanos();
        long emptyNanos = emptyTtl.toNanos();
        return new Expiry<>() {
            @Override
            public long expireAfterCreate(Long key, List<RecommendationDto> value, long currentTime) {
                return isEmpty(value) ? emptyNanos : normalNanos;
            }

            @Override
            public long expireAfterUpdate(Long key, List<RecommendationDto> value,
                                          long currentTime, long currentDuration) {
                return isEmpty(value) ? emptyNanos : normalNanos;
            }

            @Override
            public long expireAfterRead(Long key, List<RecommendationDto> value,
                                        long currentTime, long currentDuration) {
                return currentDuration;
            }
        };
    }

    private static boolean isEmpty(List<RecommendationDto> value) {
        return value == null || value.isEmpty();
    }
}
