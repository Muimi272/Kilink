package club.muimi.kilink.config;

import club.muimi.kilink.dao.AdminDao;
import club.muimi.kilink.entity.Admin;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class AdminInitializer implements CommandLineRunner {

    private final AdminDao adminDao;
    private final AdminConfig adminConfig;

    private final BCryptPasswordEncoder bCryptPasswordEncoder;

    public AdminInitializer(AdminDao adminDao, AdminConfig adminConfig, BCryptPasswordEncoder bCryptPasswordEncoder) {
        this.adminDao = adminDao;
        this.adminConfig = adminConfig;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
    }

    @Override
    @NullMarked
    public void run(String... args) throws Exception {
        if (!adminConfig.isUpdate()) {
            return;
        }
        if (adminConfig.getUsername() == null || adminConfig.getPassword() == null) {
            throw new RuntimeException("Admin username or password is not set in the configuration.");
        }
        if (adminConfig.getPassword().isBlank() || adminConfig.getUsername().isBlank()) {
            throw new RuntimeException("Admin username or password is blank.");
        }
        log.info("Initializing admin user...");
        if (adminConfig.getUsername().equals("admin") || adminConfig.getPassword().equals("123456")) {
            log.warn("You should change the default administrator account and password configuration as soon as possible.");
        }
        adminDao.deleteAll();
        adminDao.save(Admin.builder()
                .username(adminConfig.getUsername())
                .hashPassword(bCryptPasswordEncoder.encode(adminConfig.getPassword()))
                .build());
    }
}
