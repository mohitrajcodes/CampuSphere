package com.campussphere.security;

import com.campussphere.entity.User;
import com.campussphere.repository.UserRepository;
import com.campussphere.service.AuditService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class LoginAttemptService {

    private final UserRepository userRepository;
    private final AuditService auditService;

    @Value("${app.security.max-failed-attempts:5}")
    private int maxFailedAttempts;

    @Value("${app.security.lock-duration-minutes:15}")
    private int lockDurationMinutes;

    public LoginAttemptService(UserRepository userRepository, AuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public void loginSucceeded(String email, String ipAddress) {
        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            user.setFailedLoginAttempts(0);
            user.setAccountLocked(false);
            user.setLockUntil(null);
            user.setLastLoginAt(LocalDateTime.now());
            userRepository.save(user);
            auditService.log(user, "LOGIN_SUCCESS", "User", user.getId().toString(), "User logged in", ipAddress);
        });
    }

    @Transactional
    public void loginFailed(String email, String ipAddress, String reason) {
        if (email == null || email.isBlank()) {
            return;
        }
        userRepository.findByEmailIgnoreCase(email.trim()).ifPresentOrElse(user -> {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= maxFailedAttempts) {
                user.setAccountLocked(true);
                user.setLockUntil(LocalDateTime.now().plusMinutes(lockDurationMinutes));
            }
            userRepository.save(user);
            auditService.log(user, "LOGIN_FAILED", "User", user.getId().toString(),
                    "Failed login (" + attempts + "/" + maxFailedAttempts + "): " + reason, ipAddress);
        }, () -> auditService.logAnonymous(email.trim(), "LOGIN_FAILED", "User", null,
                "Failed login attempt for unknown account: " + reason, ipAddress));
    }
}
