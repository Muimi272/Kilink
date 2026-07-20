package club.muimi.kilink.dao;

import club.muimi.kilink.entity.BlackIp;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlackIpDao extends JpaRepository<BlackIp, Integer> {
    boolean existsByIp(String ip);

    @Transactional
    void deleteByIp(String ip);
}
