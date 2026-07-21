package club.muimi.kilink.dao;

import club.muimi.kilink.entity.VisitLog;
import jakarta.transaction.Transactional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface VisitLogDao extends JpaRepository<VisitLog, Long> {
    @Transactional
    int deleteByVisitTimeBefore(LocalDateTime limitDate);

    @NullMarked
    Page<VisitLog> findAll(Pageable pageable);
}
