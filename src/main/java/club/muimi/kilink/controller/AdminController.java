package club.muimi.kilink.controller;

import club.muimi.kilink.dao.*;
import club.muimi.kilink.dto.AdminProfile;
import club.muimi.kilink.dto.SimpleRequest;
import club.muimi.kilink.dto.Result;
import club.muimi.kilink.entity.*;
import club.muimi.kilink.entity.enums.OperationType;
import club.muimi.kilink.exception.BusinessException;
import club.muimi.kilink.util.ResponseUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.google.common.hash.BloomFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@SuppressWarnings({"UnstableApiUsage"})
@RestController
@RequestMapping("/back")
public class AdminController {

    private final LinkDao linkDao;
    private final BlackIpDao blackIpDao;
    private final AdminDao adminDao;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final Cache<String, Link> hotLinkCache;
    private final VisitLogDao visitLogDao;
    private final CreateLogDao createLogDao;
    private final SystemLogDao systemLogDao;
    private final BloomFilter<String> bloomFilter;

    public AdminController(LinkDao linkDao,
                           BlackIpDao blackIpDao,
                           AdminDao adminDao,
                           BCryptPasswordEncoder bCryptPasswordEncoder,
                           Cache<String, Link> hotLinkCache,
                           VisitLogDao visitLogDao,
                           CreateLogDao createLogDao,
                           SystemLogDao systemLogDao, BloomFilter<String> bloomFilter) {
        this.linkDao = linkDao;
        this.blackIpDao = blackIpDao;
        this.adminDao = adminDao;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
        this.hotLinkCache = hotLinkCache;
        this.visitLogDao = visitLogDao;
        this.createLogDao = createLogDao;
        this.systemLogDao = systemLogDao;
        this.bloomFilter = bloomFilter;
    }

    @GetMapping("/links")
    public ResponseEntity<Result<List<Link>>> getLinks() {
        List<Link> links = linkDao.findAll();
        return ResponseUtil.ok(links);
    }

    @GetMapping("/link/{ip}")
    public ResponseEntity<Result<List<Link>>> getLinkByIp(@PathVariable String ip) {
        List<Link> links = linkDao.findByCreatorIp(ip);
        return ResponseUtil.ok(links);
    }

    @PostMapping("/link/ban")
    public ResponseEntity<Result<String>> banLink(@RequestBody SimpleRequest<Integer> request) {
        if (request == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        Integer id = request.getValue();
        if (id == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        Link link = linkDao.findById(id).orElse(null);
        if (link != null) {
            link.setEnabled(false);
            linkDao.save(link);
            hotLinkCache.invalidate(link.getShortLink());
            systemLogDao.save(SystemLog.builder()
                    .message("Banned link " + link.getShortLink())
                    .operationType(OperationType.BAN)
                    .build());
            return ResponseUtil.ok("Link banned successfully");
        }
        return ResponseUtil.badRequest(404, "Link not found");
    }

    @PostMapping("/link/unban")
    public ResponseEntity<Result<String>> unbanLink(@RequestBody SimpleRequest<Integer> request) {
        if (request == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        Integer id = request.getValue();
        if (id == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        Link link = linkDao.findById(id).orElse(null);
        if (link != null) {
            link.setEnabled(true);
            linkDao.save(link);
            hotLinkCache.invalidate(link.getShortLink());
            bloomFilter.put(link.getShortLink());
            systemLogDao.save(SystemLog.builder()
                    .message("Unbanned link " + link.getShortLink())
                    .operationType(OperationType.UNBAN)
                    .build());
            return ResponseUtil.ok("Link unbanned successfully");
        }
        return ResponseUtil.badRequest(404, "Link not found");
    }

    @GetMapping("/ip/black")
    public ResponseEntity<Result<List<BlackIp>>> getBlackIps() {
        List<BlackIp> blackIps = blackIpDao.findAll();
        return ResponseUtil.ok(blackIps);
    }

    @PostMapping("/ip/ban")
    public ResponseEntity<Result<String>> banIp(@RequestBody SimpleRequest<String> request) {
        if (request == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        String ip = request.getValue();
        if (ip == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        ip = ip.trim();
        if (blackIpDao.existsByIp(ip)) {
            return ResponseUtil.badRequest(409, "Ip already banned");
        }
        blackIpDao.save(BlackIp.builder().ip(ip).build());
        systemLogDao.save(SystemLog.builder()
                .message("Banned IP " + ip)
                .operationType(OperationType.BAN)
                .build());
        return ResponseUtil.ok("IP banned successfully");
    }

    @PostMapping("/ip/unban")
    public ResponseEntity<Result<String>> unbanIp(@RequestBody SimpleRequest<String> request) {
        if (request == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        String ip = request.getValue();
        if (ip == null) {
            return ResponseUtil.badRequest(400, "Invalid request");
        }
        ip = ip.trim();
        if (!blackIpDao.existsByIp(ip)) {
            return ResponseUtil.badRequest(409, "Ip already unbanned");
        }
        blackIpDao.deleteByIp(ip);
        systemLogDao.save(SystemLog.builder()
                .message("Unbanned IP " + ip)
                .operationType(OperationType.UNBAN)
                .build());
        return ResponseUtil.ok("IP unbanned successfully");
    }

    @PostMapping("/updateProfile")
    public ResponseEntity<Result<String>> changeAdminProfile(@RequestBody AdminProfile adminProfile, HttpServletRequest request) {
        if (adminProfile == null || adminProfile.getPassword() == null || adminProfile.getName() == null) {
            return ResponseUtil.badRequest(400, "Invalid admin profile");
        }
        Admin admin = adminDao.findByUsername(adminProfile.getName());
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return ResponseUtil.badRequest(400, "Unauthorized");
        }
        String currentUsername = auth.getName();
        if (admin == null) {
            return ResponseUtil.badRequest(404, "Admin not found");
        }
        if (currentUsername == null || !currentUsername.equals(admin.getUsername())) {
            return ResponseUtil.badRequest(400, "Unauthorized");
        }
        if (!bCryptPasswordEncoder.matches(adminProfile.getPassword(), admin.getHashPassword())) {
            return ResponseUtil.badRequest(400, "Wrong password");
        }
        if (adminProfile.getNewName() == null || adminProfile.getNewName().trim().isEmpty()) {
            return ResponseUtil.badRequest(400, "New name is empty");
        }
        if (adminProfile.getNewPassword() == null || adminProfile.getNewPassword().trim().isEmpty() || adminProfile.getNewPassword().length() < 6) {
            return ResponseUtil.badRequest(400, "Invalid new password");
        }
        try {
            admin.setUsername(adminProfile.getNewName());
            admin.setHashPassword(bCryptPasswordEncoder.encode(adminProfile.getNewPassword()));
            adminDao.save(admin);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(409, "Username already exists");
        }

        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        systemLogDao.save(SystemLog.builder()
                .message("Update admin profile")
                .operationType(OperationType.UPDATE)
                .build());
        return ResponseUtil.ok("Admin profile updated successfully");
    }

    @GetMapping("/log/visit")
    public ResponseEntity<Result<Page<VisitLog>>> getVisitLogs(@PageableDefault(size = 15, sort = "visitTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseUtil.ok(visitLogDao.findAll(pageable));
    }

    @GetMapping("/log/create")
    public ResponseEntity<Result<Page<CreateLog>>> getCreateLogs(@PageableDefault(size = 15, sort = "createTime", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseUtil.ok(createLogDao.findAll(pageable));
    }

    @GetMapping("/log/system")
    public ResponseEntity<Result<Page<SystemLog>>> getSystemLogs(@PageableDefault(size = 15, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseUtil.ok(systemLogDao.findAll(pageable));
    }
}
