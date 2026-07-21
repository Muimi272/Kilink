package club.muimi.kilink.dao;

import club.muimi.kilink.entity.CreateLog;
import jakarta.transaction.Transactional;
import org.jspecify.annotations.NullMarked;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface CreateLogDao extends JpaRepository<CreateLog, Integer> {

    @Transactional
    int deleteByCreateTimeBefore(LocalDateTime limitDate);

    @NullMarked
    Page<CreateLog> findAll(Pageable pageable);
}
