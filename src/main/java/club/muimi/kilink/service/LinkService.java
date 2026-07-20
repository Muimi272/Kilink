package club.muimi.kilink.service;

import club.muimi.kilink.dao.LinkDao;
import club.muimi.kilink.entity.Link;
import club.muimi.kilink.exception.BusinessException;
import club.muimi.kilink.util.Logger;
import club.muimi.kilink.util.RandomShortCodeUtil;
import com.github.benmanes.caffeine.cache.Cache;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class LinkService {

    @Qualifier("hotLinkCache")
    private final Cache<String, String> hotLinkCache;

    private final LinkDao linkDao;
    private final Logger logger;

    private final RandomShortCodeUtil randomShortCodeUtil;


    private static final int MAX_RETRY = 5;

    public LinkService(Cache<String, String> hotLinkCache, LinkDao linkDao, Logger logger, RandomShortCodeUtil randomShortCodeUtil) {
        this.hotLinkCache = hotLinkCache;
        this.linkDao = linkDao;
        this.logger = logger;
        this.randomShortCodeUtil = randomShortCodeUtil;
    }

    public String createLink(String targetAddress, String creatorIp) {
        int retryCount = 0;
        while (retryCount < MAX_RETRY) {
            String shortLink = randomShortCodeUtil.generate();
            Link link = Link.builder()
                    .shortLink(shortLink)
                    .target(targetAddress)
                    .creatorIp(creatorIp)
                    .build();
            try {
                linkDao.save(link);
                return link.getShortLink();
            } catch (DataIntegrityViolationException e) {
                retryCount++;
            }
        }
        throw new BusinessException(500, "Short link generation failed, please try again");
    }

    public String getTarget(String shortLink, String clientIp, String userAgent) {
        String target = hotLinkCache.getIfPresent(shortLink);
        if (target == null) {
            Link link = linkDao.findByShortLink(shortLink);
            if (link != null) {
                if (link.getEnabled() == null || !link.getEnabled()) {
                    hotLinkCache.invalidate(shortLink);
                    logger.logVisit(shortLink, clientIp, userAgent, false);
                    throw new BusinessException(404, "Short links have been disabled");
                }
                target = link.getTarget();
                hotLinkCache.put(shortLink, target);
            } else {
                logger.logVisit(shortLink, clientIp, userAgent, false);
                return null;
            }
        }
        logger.logVisit(shortLink, clientIp, userAgent, true);
        return target;
    }


}
