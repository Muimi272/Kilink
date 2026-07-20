package club.muimi.kilink.dao;

import club.muimi.kilink.entity.Admin;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminDao extends JpaRepository<Admin,Integer> {
    Admin findByUsername(String username);
}
