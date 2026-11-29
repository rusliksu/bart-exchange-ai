package com.example.bartexchangeai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.recommendation.cache")
public record RecommendationCacheProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("10m") Duration ttl,
        @DefaultValue("2m") Duration emptyTtl,
        @DefaultValue("1000") int maxSize) {

    public RecommendationCacheProperties {
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("app.recommendation.cache.ttl must be positive");
        }
        if (emptyTtl == null || emptyTtl.isNegative() || emptyTtl.isZero()) {
            throw new IllegalArgumentException("app.recommendation.cache.empty-ttl must be positive");
        }
        if (emptyTtl.compareTo(ttl) > 0) {
            throw new IllegalArgumentException("app.recommendation.cache.empty-ttl must not exceed ttl");
        }
        if (maxSize <= 0) {
            throw new IllegalArgumentException("app.recommendation.cache.max-size must be positive");
        }
    }
}
