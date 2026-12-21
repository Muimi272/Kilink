package club.muimi.kilink.config;

import club.muimi.kilink.entity.Link;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Configuration
public class CaffeineCacheConfig {

    private final CaffeineConfig caffeineConfig;

    public CaffeineCacheConfig(CaffeineConfig caffeineConfig) {
        this.caffeineConfig = caffeineConfig;
    }

    @Bean(name = "rateLimitCache")
    public Cache<String, AtomicInteger> rateLimitCache() {
        return Caffeine.newBuilder()
                .expireAfterWrite(caffeineConfig.getRateCacheTime(), TimeUnit.MINUTES)
                .maximumSize(caffeineConfig.getRateCacheSize())
                .build();
    }

    @Bean(name = "hotLinkCache")
    public Cache<String, Link> hotLinkCache() {
        return Caffeine.newBuilder()
                .expireAfterAccess(caffeineConfig.getHotLinkCacheTime(), TimeUnit.MINUTES)
                .maximumSize(caffeineConfig.getHotLinkCacheSize())
                .build();
    }
}
