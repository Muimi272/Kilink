package club.muimi.kilink.security;

import club.muimi.kilink.dao.AdminDao;
import club.muimi.kilink.entity.Admin;
import org.jspecify.annotations.NullMarked;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {
    AdminDao adminDao;

    public UserDetailsServiceImpl(AdminDao adminDao) {
        this.adminDao = adminDao;
    }

    @Override
    @NullMarked
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Admin admin = adminDao.findByUsername(username);
        if (admin == null) throw new UsernameNotFoundException("用户不存在");

        return new org.springframework.security.core.userdetails.User(
                admin.getUsername(),
                admin.getHashPassword(),
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
    }
}
