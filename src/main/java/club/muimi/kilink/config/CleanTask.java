package club.muimi.kilink.config;

import club.muimi.kilink.dao.CreateLogDao;
import club.muimi.kilink.dao.LinkDao;
import club.muimi.kilink.dao.SystemLogDao;
import club.muimi.kilink.dao.VisitLogDao;
import club.muimi.kilink.entity.Link;
import club.muimi.kilink.entity.SystemLog;
import club.muimi.kilink.entity.enums.OperationType;
import com.github.benmanes.caffeine.cache.Cache;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@Slf4j
public class CleanTask {

    private final VisitLogDao visitLogDao;
    private final CreateLogDao createLogDao;
    private final SystemLogDao systemLogDao;
    private final LinkDao linkDao;
    private final Cache<String, String> hotLinkCache;
    private final LogConfig logConfig;

    public CleanTask(VisitLogDao visitLogDao,
                     CreateLogDao createLogDao,
                     SystemLogDao systemLogDao,
                     LinkDao linkDao,
                     Cache<String, String> hotLinkCache,
                     LogConfig logConfig) {
        this.visitLogDao = visitLogDao;
        this.createLogDao = createLogDao;
        this.systemLogDao = systemLogDao;
        this.linkDao = linkDao;
        this.hotLinkCache = hotLinkCache;
        this.logConfig = logConfig;
    }

    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanOldLogs() {
        LocalDateTime visitLogLimitDate = LocalDateTime.now().minusDays(logConfig.getVisitLogRetentionDays());
        LocalDateTime createLogLimitDate = LocalDateTime.now().minusDays(logConfig.getCreateLogRetentionDays());
        int deletedVisitLogRows = visitLogDao.deleteByVisitTimeBefore(visitLogLimitDate);
        int deletedCreateLogRows = createLogDao.deleteByCreateTimeBefore(createLogLimitDate);
        List<Link> existingLinks = linkDao.findByExpirationTimeBefore(LocalDateTime.now());
        for (Link link : existingLinks) {
            hotLinkCache.invalidate(link.getShortLink());
        }
        int deletedExpiredLinks = linkDao.deleteByExpirationTimeBefore(LocalDateTime.now());
        systemLogDao.save(SystemLog.builder()
                .message("Scheduled cleanup complete. " + deletedVisitLogRows + " expired visit logs entries have been deleted.")
                .operationType(OperationType.CLEAN)
                .build());
        systemLogDao.save(SystemLog.builder()
                .message("Scheduled cleanup complete. " + deletedCreateLogRows + " expired create logs entries have been deleted.")
                .operationType(OperationType.CLEAN)
                .build());
        systemLogDao.save(SystemLog.builder()
                .message("Scheduled cleanup complete. " + deletedExpiredLinks + " expired links have been deleted.")
                .operationType(OperationType.CLEAN)
                .build());
    }
}
