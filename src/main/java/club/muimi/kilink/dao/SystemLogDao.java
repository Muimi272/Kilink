package club.muimi.kilink.dao;

import club.muimi.kilink.entity.SystemLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SystemLogDao extends JpaRepository<SystemLog, Integer> {
}
