package club.muimi.kilink.dao;

import club.muimi.kilink.entity.Link;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LinkDao extends JpaRepository<Link, Integer> {
    boolean existsByShortLink(String shortLink);
    Link findByShortLink(String shortLink);
    List<Link> findByCreatorIp(String creatorIp);
}
