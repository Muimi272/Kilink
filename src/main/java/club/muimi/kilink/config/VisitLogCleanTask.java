package club.muimi.kilink.config;

import club.muimi.kilink.dao.VisitLogDao;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@Slf4j
public class VisitLogCleanTask {

    private final VisitLogDao visitLogDao;
    public VisitLogCleanTask(VisitLogDao visitLogDao) {
        this.visitLogDao = visitLogDao;
    }

    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanOldLogs() {
        LocalDateTime limitDate = LocalDateTime.now().minusDays(30);
        int deletedRows = visitLogDao.deleteByVisitTimeBefore(limitDate);
        log.info("Scheduled cleanup complete. {} expired data entries have been deleted.", deletedRows);
    }
}
