package com.example.bartexchangeai.config;

import com.example.bartexchangeai.dto.RecommendationDto;
import com.example.bartexchangeai.service.cache.RecommendationCache;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RecommendationCacheProperties.class)
public class RecommendationCacheConfig {

    @Bean
    public RecommendationCache recommendationCache(RecommendationCacheProperties properties,
                                                   MeterRegistry meterRegistry) {
        Cache<Long, List<RecommendationDto>> cache = Caffeine.newBuilder()
                .maximumSize(properties.maxSize())
                .recordStats()
                .expireAfter(RecommendationCache.ttlExpiry(properties.ttl(), properties.emptyTtl()))
                .build();
        CaffeineCacheMetrics.monitor(meterRegistry, cache, "recommendations-ai");
        return new RecommendationCache(cache, properties.enabled());
    }
}
