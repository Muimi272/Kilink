package club.muimi.kilink.service;

import club.muimi.kilink.dao.LinkDao;
import club.muimi.kilink.entity.Link;
import club.muimi.kilink.entity.enums.CreateType;
import club.muimi.kilink.exception.BusinessException;
import club.muimi.kilink.util.CreateLogger;
import club.muimi.kilink.util.VisitLogger;
import club.muimi.kilink.util.RandomShortCodeUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.google.common.hash.BloomFilter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@SuppressWarnings("UnstableApiUsage")
@Service
public class LinkService {

    @Qualifier("hotLinkCache")
    private final Cache<String, Link> hotLinkCache;

    private final LinkDao linkDao;
    private final VisitLogger visitLogger;
    private final CreateLogger createLogger;
    private final BloomFilter<String> bloomFilter;

    private final RandomShortCodeUtil randomShortCodeUtil;


    private static final int MAX_RETRY = 5;

    public LinkService(Cache<String, Link> hotLinkCache,
                       LinkDao linkDao, VisitLogger visitLogger,
                       CreateLogger createLogger,
                       BloomFilter<String> bloomFilter,
                       RandomShortCodeUtil randomShortCodeUtil) {
        this.hotLinkCache = hotLinkCache;
        this.linkDao = linkDao;
        this.visitLogger = visitLogger;
        this.createLogger = createLogger;
        this.bloomFilter = bloomFilter;
        this.randomShortCodeUtil = randomShortCodeUtil;
    }

    public String createLink(String targetAddress, String creatorIp, String userAgent, Integer expirationDays) {
        int retryCount = 0;
        while (retryCount < MAX_RETRY) {
            Link existLink = linkDao.findByTarget(targetAddress);
            if (existLink != null) {
                if (existLink.getEnabled() == null || !existLink.getEnabled()) {
                    createLogger.logCreate(existLink.getShortLink(), existLink.getTarget(), creatorIp, userAgent, CreateType.FAILURE);
                    throw new BusinessException(400, "Target have been disabled");
                }
                if (expirationDays == 0 && existLink.getExpirationTime().isBefore(LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999999999))) {
                    existLink.setExpirationTime(LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999999999));
                    linkDao.save(existLink);
                    bloomFilter.put(existLink.getShortLink());
                    createLogger.logCreate(existLink.getShortLink(), existLink.getTarget(), creatorIp, userAgent, CreateType.RENEWAL);
                    return existLink.getShortLink();
                } else if (expirationDays == 0) {
                    createLogger.logCreate(existLink.getShortLink(), existLink.getTarget(), creatorIp, userAgent, CreateType.REUSE);
                    return existLink.getShortLink();
                }
                if (existLink.getExpirationTime().isBefore(LocalDateTime.now().plusDays(expirationDays))) {
                    existLink.setExpirationTime(LocalDateTime.now().plusDays(expirationDays));
                    linkDao.save(existLink);
                    bloomFilter.put(existLink.getShortLink());
                    createLogger.logCreate(existLink.getShortLink(), existLink.getTarget(), creatorIp, userAgent, CreateType.RENEWAL);
                } else {
                    createLogger.logCreate(existLink.getShortLink(), existLink.getTarget(), creatorIp, userAgent, CreateType.REUSE);
                }
                hotLinkCache.invalidate(existLink.getShortLink());
                return existLink.getShortLink();
            }
            String shortLink = randomShortCodeUtil.generate();
            Link link = Link.builder()
                    .shortLink(shortLink)
                    .target(targetAddress)
                    .creatorIp(creatorIp)
                    .expirationTime(expirationDays == 0 ? LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999999999)
                            : LocalDateTime.now().plusDays(expirationDays))
                    .build();
            try {
                linkDao.save(link);
                bloomFilter.put(shortLink);
                createLogger.logCreate(link.getShortLink(), link.getTarget(), creatorIp, userAgent, CreateType.CREATE);
                return link.getShortLink();
            } catch (DataIntegrityViolationException e) {
                retryCount++;
            }
        }
        createLogger.logCreate(null, targetAddress, creatorIp, userAgent, CreateType.FAILURE);
        throw new BusinessException(500, "Short link generation failed, please try again");
    }

    public String getTarget(String shortLink, String clientIp, String userAgent) {
        Link hotLink = hotLinkCache.getIfPresent(shortLink);
        if (hotLink != null) {
            if (hotLink.getEnabled() == null || !hotLink.getEnabled()) {
                hotLinkCache.invalidate(shortLink);
            } else if (hotLink.getExpirationTime().isBefore(LocalDateTime.now())) {
                hotLinkCache.invalidate(shortLink);
            } else {
                String target = hotLink.getTarget();
                visitLogger.logVisit(shortLink, clientIp, userAgent, true);
                return target;
            }
        }
        if (!bloomFilter.mightContain(shortLink)) {
            visitLogger.logVisit(shortLink, clientIp, userAgent, false);
            return null;
        }
        Link link = linkDao.findByShortLink(shortLink);
        if (link != null) {
            if (link.getEnabled() == null || !link.getEnabled()) {
                hotLinkCache.invalidate(shortLink);
                visitLogger.logVisit(shortLink, clientIp, userAgent, false);
                throw new BusinessException(404, "Short links have been disabled");
            }
            if (link.getExpirationTime().isBefore(LocalDateTime.now())) {
                visitLogger.logVisit(shortLink, clientIp, userAgent, false);
                throw new BusinessException(404, "Short link has expired");
            }
            String target = link.getTarget();
            hotLinkCache.put(shortLink, link);
            visitLogger.logVisit(shortLink, clientIp, userAgent, true);
            return target;
        } else {
            visitLogger.logVisit(shortLink, clientIp, userAgent, false);
            return null;
        }
    }
}
