package club.muimi.kilink.dao;

import club.muimi.kilink.entity.VisitLog;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface VisitLogDao extends JpaRepository<VisitLog, Long> {
    @Transactional
    int deleteByVisitTimeBefore(LocalDateTime limitDate);
}
