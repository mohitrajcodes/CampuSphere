package com.campussphere.config;

import com.campussphere.entity.User;
import com.campussphere.enums.UserRole;
import com.campussphere.repository.UserRepository;
import com.campussphere.service.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Value("${app.bootstrap.super-admin.email:}")
    private String superAdminEmail;

    @Value("${app.bootstrap.super-admin.password:}")
    private String superAdminPassword;

    @Value("${app.bootstrap.super-admin.full-name:BCET Platform Administrator}")
    private String superAdminName;

    public SuperAdminBootstrapRunner(UserRepository userRepository,
                                     PasswordEncoder passwordEncoder,
                                     AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(UserRole.SUPER_ADMIN)) {
            return;
        }
        if (superAdminEmail == null || superAdminEmail.isBlank()
                || superAdminPassword == null || superAdminPassword.isBlank()) {
            log.warn("No SUPER_ADMIN exists and SUPER_ADMIN_EMAIL / SUPER_ADMIN_PASSWORD are not configured. Super Admin bootstrap skipped.");
            return;
        }
        String normalizedEmail = superAdminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.warn("Cannot bootstrap Super Admin: email {} already exists.", normalizedEmail);
            return;
        }

        User admin = new User();
        admin.setFullName(superAdminName != null && !superAdminName.isBlank() ? superAdminName.trim() : "BCET Platform Administrator");
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(superAdminPassword));
        admin.setRole(UserRole.SUPER_ADMIN);
        admin.setEnabled(true);
        admin.setEmailVerified(true);
        admin = userRepository.save(admin);

        auditService.log(admin, "SUPER_ADMIN_BOOTSTRAPPED", "User", admin.getId().toString(),
                "Initial Super Admin bootstrapped via environment configuration", "system");
        log.info("Initial Super Admin bootstrapped successfully for {}", normalizedEmail);
    }
}
