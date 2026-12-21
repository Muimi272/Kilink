package club.muimi.kilink.dao;

import club.muimi.kilink.entity.Link;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface LinkDao extends JpaRepository<Link, Integer> {

    Link findByShortLink(String shortLink);

    List<Link> findByCreatorIp(String creatorIp);

    Link findByTarget(String target);

    List<Link> findByExpirationTimeBefore(LocalDateTime expirationDate);

    @Query("SELECT l.shortLink FROM Link l WHERE l.enabled = true AND l.expirationTime > :now")
    List<String> findAllShortLinks(@Param("now") LocalDateTime now);

    @Transactional
    int deleteByExpirationTimeBefore(LocalDateTime limitDate);
}
