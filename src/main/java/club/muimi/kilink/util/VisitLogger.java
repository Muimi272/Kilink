package club.muimi.kilink.util;

import club.muimi.kilink.dao.VisitLogDao;
import club.muimi.kilink.entity.VisitLog;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class VisitLogger {

    VisitLogDao visitLogDao;

    public VisitLogger(VisitLogDao visitLogDao) {
        this.visitLogDao = visitLogDao;
    }

    @Async
    public void logVisit(String shortLink, String clientIp, String userAgent, Boolean success) {
        VisitLog log = VisitLog.builder()
                .shortLink(shortLink == null ? "UNKNOWN" : shortLink)
                .visitorIp(clientIp == null ? "UNKNOWN" : clientIp)
                .userAgent(userAgent == null ? "UNKNOWN" : userAgent)
                .success(success)
                .build();
        visitLogDao.save(log);
    }
}
