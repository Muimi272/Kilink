package club.muimi.kilink.util;

import club.muimi.kilink.dao.CreateLogDao;
import club.muimi.kilink.entity.CreateLog;
import club.muimi.kilink.entity.enums.CreateType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class CreateLogger {

    CreateLogDao createLogDao;

    public CreateLogger(CreateLogDao createLogDao) {
        this.createLogDao = createLogDao;
    }

    @Async
    public void logCreate(String shortLink, String target, String clientIp, String userAgent, CreateType type) {
        CreateLog log = CreateLog.builder()
                .shortLink(shortLink == null ? "UNKNOWN" : shortLink)
                .target(target == null ? "UNKNOWN" : target)
                .creatorIp(clientIp == null ? "UNKNOWN" : clientIp)
                .userAgent(userAgent == null ? "UNKNOWN" : userAgent)
                .createType(type)
                .build();
        createLogDao.save(log);
    }
}
