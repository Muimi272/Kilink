package club.muimi.kilink.service;

import club.muimi.kilink.config.CaffeineConfig;
import club.muimi.kilink.dao.BlackIpDao;
import club.muimi.kilink.dto.IpObject;
import club.muimi.kilink.util.RequestUtil;
import com.github.benmanes.caffeine.cache.Cache;
import jakarta.servlet.http.HttpServletRequest;
import lombok.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

@Service
public class LimiterService {
    @Qualifier("rateLimitCache")
    private final Cache<String, AtomicInteger> rateLimiterCache;
    private final CaffeineConfig caffeineConfig;
    private final BlackIpDao blackIpDao;

    public LimiterService(Cache<String, AtomicInteger> rateLimiterCache, CaffeineConfig caffeineConfig, BlackIpDao blackIpDao) {
        this.rateLimiterCache = rateLimiterCache;
        this.caffeineConfig = caffeineConfig;
        this.blackIpDao = blackIpDao;
    }

    public IpObject checkIpLimitRate(HttpServletRequest request) {
        String ip = RequestUtil.getClientIp(request);
        if (ip == null || ip.isEmpty() || ip.equalsIgnoreCase("unknown")) {
            return IpObject.builder()
                    .ip(null)
                    .message("Invalid IP Address")
                    .success(false)
                    .code(400)
                    .build();
        }
        if (blackIpDao.existsByIp(ip)) {
            return IpObject.builder()
                    .ip(ip)
                    .message("IP is blacklisted")
                    .success(false)
                    .code(403)
                    .build();
        }
        if (isRateLimited(ip)) {
            return IpObject.builder()
                    .ip(ip)
                    .message("Rate limit exceeded")
                    .success(false)
                    .code(429)
                    .build();
        }
        return IpObject.builder()
                .ip(ip)
                .message(null)
                .success(true)
                .code(200)
                .build();
    }

    private boolean isRateLimited(String clientIp) {
        AtomicInteger counter = rateLimiterCache.get(clientIp, key -> new AtomicInteger(0));
        int count = counter.incrementAndGet();
        return count > caffeineConfig.getLimitRate();
    }


}
