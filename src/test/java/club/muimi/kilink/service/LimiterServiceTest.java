package club.muimi.kilink.service;

import club.muimi.kilink.config.CaffeineConfig;
import club.muimi.kilink.dao.BlackIpDao;
import club.muimi.kilink.dto.IpObject;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LimiterServiceTest {

    private BlackIpDao blackIpDao;
    private LimiterService limiterService;

    @BeforeEach
    void setUp() {
        Cache<String, AtomicInteger> cache = Caffeine.newBuilder().build();
        CaffeineConfig config = new CaffeineConfig();
        config.setLimitRate(2);
        blackIpDao = mock(BlackIpDao.class);
        limiterService = new LimiterService(cache, config, blackIpDao);
    }

    @Test
    void rejectsInvalidIpBeforeConsultingBlacklist() {
        HttpServletRequest request = requestFrom("unknown");

        IpObject result = limiterService.checkIpLimitRate(request);

        assertAll(
                () -> assertFalse(result.isSuccess()),
                () -> assertEquals(400, result.getCode()),
                () -> assertEquals("Invalid IP Address", result.getMessage()),
                () -> assertNull(result.getIp())
        );
        verify(blackIpDao, never()).existsByIp(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void rejectsBlacklistedIp() {
        HttpServletRequest request = requestFrom("203.0.113.7");
        when(blackIpDao.existsByIp("203.0.113.7")).thenReturn(true);

        IpObject result = limiterService.checkIpLimitRate(request);

        assertAll(
                () -> assertFalse(result.isSuccess()),
                () -> assertEquals(403, result.getCode()),
                () -> assertEquals("IP is blacklisted", result.getMessage()),
                () -> assertEquals("203.0.113.7", result.getIp())
        );
    }

    @Test
    void allowsRequestsThroughLimitAndRejectsNextRequest() {
        HttpServletRequest request = requestFrom("198.51.100.9");

        IpObject first = limiterService.checkIpLimitRate(request);
        IpObject second = limiterService.checkIpLimitRate(request);
        IpObject third = limiterService.checkIpLimitRate(request);

        assertAll(
                () -> assertTrue(first.isSuccess()),
                () -> assertEquals(200, first.getCode()),
                () -> assertTrue(second.isSuccess()),
                () -> assertFalse(third.isSuccess()),
                () -> assertEquals(429, third.getCode()),
                () -> assertEquals("Rate limit exceeded", third.getMessage())
        );
        verify(blackIpDao, org.mockito.Mockito.times(3)).existsByIp("198.51.100.9");
    }

    private HttpServletRequest requestFrom(String remoteAddress) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn(remoteAddress);
        return request;
    }
}
