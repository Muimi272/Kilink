package club.muimi.kilink.service;

import club.muimi.kilink.dao.LinkDao;
import club.muimi.kilink.entity.Link;
import club.muimi.kilink.entity.enums.CreateType;
import club.muimi.kilink.exception.BusinessException;
import club.muimi.kilink.util.CreateLogger;
import club.muimi.kilink.util.RandomShortCodeUtil;
import club.muimi.kilink.util.VisitLogger;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.google.common.hash.BloomFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SuppressWarnings("UnstableApiUsage")
class LinkServiceTest {

    private static final LocalDateTime NEVER_EXPIRES =
            LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999999999);

    private Cache<String, Link> cache;
    private LinkDao linkDao;
    private VisitLogger visitLogger;
    private CreateLogger createLogger;
    private BloomFilter<String> bloomFilter;
    private RandomShortCodeUtil shortCodeGenerator;
    private LinkService linkService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        cache = Caffeine.newBuilder().build();
        linkDao = mock(LinkDao.class);
        visitLogger = mock(VisitLogger.class);
        createLogger = mock(CreateLogger.class);
        shortCodeGenerator = mock(RandomShortCodeUtil.class);
        bloomFilter = mock(BloomFilter.class);
        when(bloomFilter.mightContain(anyString())).thenReturn(true);
        linkService = new LinkService(cache, linkDao, visitLogger, createLogger, bloomFilter, shortCodeGenerator);
    }

    @Test
    void createsNewExpiringLink() {
        when(linkDao.findByTarget("https://example.com/article")).thenReturn(null);
        when(shortCodeGenerator.generate()).thenReturn("abc123");
        LocalDateTime earliestExpiration = LocalDateTime.now().plusDays(6);

        String result = linkService.createLink(
                "https://example.com/article", "203.0.113.2", "Test Agent", 7);

        ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
        verify(linkDao).save(linkCaptor.capture());
        Link saved = linkCaptor.getValue();
        assertAll(
                () -> assertEquals("abc123", result),
                () -> assertEquals("abc123", saved.getShortLink()),
                () -> assertEquals("https://example.com/article", saved.getTarget()),
                () -> assertEquals("203.0.113.2", saved.getCreatorIp()),
                () -> assertTrue(saved.getEnabled()),
                () -> assertTrue(saved.getExpirationTime().isAfter(earliestExpiration)),
                () -> assertTrue(saved.getExpirationTime().isBefore(LocalDateTime.now().plusDays(8)))
        );
        verify(createLogger).logCreate(
                "abc123", "https://example.com/article", "203.0.113.2", "Test Agent", CreateType.CREATE);
        verify(bloomFilter).put("abc123");
    }

    @Test
    void createsPermanentLinkWhenExpirationDaysIsZero() {
        when(linkDao.findByTarget("https://example.com/permanent")).thenReturn(null);
        when(shortCodeGenerator.generate()).thenReturn("forever");

        linkService.createLink("https://example.com/permanent", "203.0.113.3", null, 0);

        ArgumentCaptor<Link> linkCaptor = ArgumentCaptor.forClass(Link.class);
        verify(linkDao).save(linkCaptor.capture());
        assertEquals(NEVER_EXPIRES, linkCaptor.getValue().getExpirationTime());
    }

    @Test
    void reusesExistingLinkThatAlreadyOutlivesRequest() {
        Link existing = link("reuse1", "https://example.com/reuse", LocalDateTime.now().plusDays(30), true);
        cache.put(existing.getShortLink(), existing);
        when(linkDao.findByTarget(existing.getTarget())).thenReturn(existing);

        String result = linkService.createLink(existing.getTarget(), "198.51.100.4", "Agent", 7);

        assertAll(
                () -> assertEquals("reuse1", result),
                () -> assertNull(cache.getIfPresent("reuse1"))
        );
        verify(linkDao, never()).save(any(Link.class));
        verify(createLogger).logCreate(
                "reuse1", existing.getTarget(), "198.51.100.4", "Agent", CreateType.REUSE);
        verifyNoInteractions(shortCodeGenerator);
    }

    @Test
    void renewsExistingLinkWhenRequestedExpirationIsLater() {
        Link existing = link("renew1", "https://example.com/renew", LocalDateTime.now().plusDays(1), true);
        cache.put(existing.getShortLink(), existing);
        when(linkDao.findByTarget(existing.getTarget())).thenReturn(existing);
        LocalDateTime earliestExpiration = LocalDateTime.now().plusDays(29);

        String result = linkService.createLink(existing.getTarget(), "198.51.100.5", "Agent", 30);

        assertAll(
                () -> assertEquals("renew1", result),
                () -> assertTrue(existing.getExpirationTime().isAfter(earliestExpiration)),
                () -> assertTrue(existing.getExpirationTime().isBefore(LocalDateTime.now().plusDays(31))),
                () -> assertNull(cache.getIfPresent("renew1"))
        );
        verify(linkDao).save(existing);
        verify(createLogger).logCreate(
                "renew1", existing.getTarget(), "198.51.100.5", "Agent", CreateType.RENEWAL);
    }

    @Test
    void convertsExistingLinkToPermanent() {
        Link existing = link("renew2", "https://example.com/keep", LocalDateTime.now().plusDays(20), true);
        when(linkDao.findByTarget(existing.getTarget())).thenReturn(existing);

        String result = linkService.createLink(existing.getTarget(), "192.0.2.3", null, 0);

        assertAll(
                () -> assertEquals("renew2", result),
                () -> assertEquals(NEVER_EXPIRES, existing.getExpirationTime())
        );
        verify(linkDao).save(existing);
        verify(createLogger).logCreate(
                "renew2", existing.getTarget(), "192.0.2.3", null, CreateType.RENEWAL);
    }

    @Test
    void rejectsCreationForDisabledExistingTarget() {
        Link existing = link("off001", "https://example.com/disabled", LocalDateTime.now().plusDays(5), false);
        when(linkDao.findByTarget(existing.getTarget())).thenReturn(existing);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> linkService.createLink(existing.getTarget(), "192.0.2.10", "Agent", 1));

        assertAll(
                () -> assertEquals(400, exception.getCode()),
                () -> assertEquals("Target have been disabled", exception.getMessage())
        );
        verify(createLogger).logCreate(
                "off001", existing.getTarget(), "192.0.2.10", "Agent", CreateType.FAILURE);
        verify(linkDao, never()).save(any(Link.class));
        verifyNoInteractions(shortCodeGenerator);
    }

    @Test
    void failsAfterFiveShortCodeCollisions() {
        when(linkDao.findByTarget("https://example.com/collisions")).thenReturn(null);
        when(shortCodeGenerator.generate()).thenReturn("same01");
        doThrow(new DataIntegrityViolationException("collision")).when(linkDao).save(any(Link.class));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> linkService.createLink("https://example.com/collisions", "192.0.2.11", "Agent", 1));

        assertAll(
                () -> assertEquals(500, exception.getCode()),
                () -> assertEquals("Short link generation failed, please try again", exception.getMessage())
        );
        verify(shortCodeGenerator, times(5)).generate();
        verify(linkDao, times(5)).save(any(Link.class));
        verify(createLogger).logCreate(
                null, "https://example.com/collisions", "192.0.2.11", "Agent", CreateType.FAILURE);
    }

    @Test
    void returnsValidCachedTargetWithoutDatabaseLookup() {
        Link cached = link("hot001", "https://example.com/hot", LocalDateTime.now().plusMinutes(10), true);
        cache.put(cached.getShortLink(), cached);

        String result = linkService.getTarget("hot001", "203.0.113.20", "Browser");

        assertEquals(cached.getTarget(), result);
        verifyNoInteractions(linkDao);
        verify(visitLogger).logVisit("hot001", "203.0.113.20", "Browser", true);
    }

    @Test
    void loadsValidTargetFromDatabaseAndCachesIt() {
        Link stored = link("cold01", "https://example.com/cold", LocalDateTime.now().plusMinutes(10), true);
        when(linkDao.findByShortLink("cold01")).thenReturn(stored);

        String result = linkService.getTarget("cold01", "203.0.113.21", null);

        assertAll(
                () -> assertEquals(stored.getTarget(), result),
                () -> assertSame(stored, cache.getIfPresent("cold01"))
        );
        verify(visitLogger).logVisit("cold01", "203.0.113.21", null, true);
    }

    @Test
    void rejectsDisabledStoredLinkAndDoesNotCacheIt() {
        Link stored = link("off002", "https://example.com/off", LocalDateTime.now().plusMinutes(10), false);
        when(linkDao.findByShortLink("off002")).thenReturn(stored);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> linkService.getTarget("off002", "203.0.113.22", "Browser"));

        assertAll(
                () -> assertEquals(404, exception.getCode()),
                () -> assertEquals("Short links have been disabled", exception.getMessage()),
                () -> assertNull(cache.getIfPresent("off002"))
        );
        verify(visitLogger).logVisit("off002", "203.0.113.22", "Browser", false);
    }

    @Test
    void rejectsExpiredStoredLink() {
        Link stored = link("old001", "https://example.com/old", LocalDateTime.now().minusSeconds(1), true);
        when(linkDao.findByShortLink("old001")).thenReturn(stored);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> linkService.getTarget("old001", "203.0.113.23", "Browser"));

        assertAll(
                () -> assertEquals(404, exception.getCode()),
                () -> assertEquals("Short link has expired", exception.getMessage()),
                () -> assertNull(cache.getIfPresent("old001"))
        );
        verify(visitLogger).logVisit("old001", "203.0.113.23", "Browser", false);
    }

    @Test
    void returnsNullAndLogsFailedVisitWhenShortCodeDoesNotExist() {
        when(linkDao.findByShortLink("missing")).thenReturn(null);

        String result = linkService.getTarget("missing", "203.0.113.24", "Browser");

        assertNull(result);
        verify(linkDao).findByShortLink("missing");
        verify(visitLogger).logVisit("missing", "203.0.113.24", "Browser", false);
    }

    @Test
    void skipsDatabaseLookupWhenBloomFilterRejectsShortCode() {
        when(bloomFilter.mightContain("absent")).thenReturn(false);

        String result = linkService.getTarget("absent", "203.0.113.26", "Browser");

        assertNull(result);
        verifyNoInteractions(linkDao);
        verify(visitLogger).logVisit("absent", "203.0.113.26", "Browser", false);
    }

    @Test
    void discardsInvalidCachedEntryBeforeUsingFreshDatabaseValue() {
        Link expired = link("refresh", "https://example.com/old-target", LocalDateTime.now().minusMinutes(1), true);
        Link fresh = link("refresh", "https://example.com/fresh-target", LocalDateTime.now().plusMinutes(10), true);
        cache.put("refresh", expired);
        when(linkDao.findByShortLink("refresh")).thenReturn(fresh);

        String result = linkService.getTarget("refresh", "203.0.113.25", "Browser");

        assertAll(
                () -> assertEquals(fresh.getTarget(), result),
                () -> assertSame(fresh, cache.getIfPresent("refresh")),
                () -> assertFalse(cache.getIfPresent("refresh").getExpirationTime().isBefore(LocalDateTime.now()))
        );
        verify(visitLogger).logVisit("refresh", "203.0.113.25", "Browser", true);
    }

    private Link link(String shortCode, String target, LocalDateTime expirationTime, boolean enabled) {
        return Link.builder()
                .shortLink(shortCode)
                .target(target)
                .creatorIp("192.0.2.1")
                .expirationTime(expirationTime)
                .enabled(enabled)
                .build();
    }
}
