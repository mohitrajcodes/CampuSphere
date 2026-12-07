package com.campussphere.service.impl;

import com.campussphere.dto.CoordinatorActivationDto;
import com.campussphere.dto.PasswordChangeDto;
import com.campussphere.dto.StudentRegistrationDto;
import com.campussphere.entity.EmailVerificationToken;
import com.campussphere.entity.StudentProfile;
import com.campussphere.entity.User;
import com.campussphere.enums.NotificationType;
import com.campussphere.enums.TokenType;
import com.campussphere.enums.UserRole;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.notification.EmailService;
import com.campussphere.repository.EmailVerificationTokenRepository;
import com.campussphere.repository.StudentProfileRepository;
import com.campussphere.repository.UserRepository;
import com.campussphere.service.AuditService;
import com.campussphere.service.AuthService;
import com.campussphere.service.NotificationService;
import com.campussphere.service.PlatformSettingService;
import com.campussphere.util.InputSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final PlatformSettingService settingService;
    private final EmailService emailService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    public AuthServiceImpl(UserRepository userRepository,
                           StudentProfileRepository studentProfileRepository,
                           EmailVerificationTokenRepository tokenRepository,
                           PasswordEncoder passwordEncoder,
                           PlatformSettingService settingService,
                           EmailService emailService,
                           NotificationService notificationService,
                           AuditService auditService) {
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.settingService = settingService;
        this.emailService = emailService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public User registerStudent(StudentRegistrationDto dto, String ipAddress) {
        String email = InputSanitizer.sanitizeText(dto.getEmail()).toLowerCase(Locale.ROOT);
        String fullName = InputSanitizer.sanitizeText(dto.getFullName());
        String studentId = InputSanitizer.sanitizeText(dto.getStudentId()).toUpperCase(Locale.ROOT);
        String department = InputSanitizer.sanitizeText(dto.getDepartment());
        String phone = InputSanitizer.sanitizeNullable(dto.getPhone());

        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessValidationException("Password and confirmation password do not match.");
        }
        if (!settingService.isEmailEligibleForStudentRegistration(email)) {
            throw new BusinessValidationException("This email address is not eligible for BCET student registration. Please use an approved college email.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessValidationException("An account with this email address already exists.");
        }
        if (studentProfileRepository.existsByStudentIdIgnoreCase(studentId)) {
            throw new BusinessValidationException("This Student ID / Roll Number is already registered.");
        }

        boolean verificationRequired = settingService.getBooleanSetting("student_email_verification_required", true);

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setRole(UserRole.STUDENT);
        user.setEnabled(true);
        user.setEmailVerified(!verificationRequired);
        user = userRepository.save(user);

        StudentProfile profile = new StudentProfile();
        profile.setUser(user);
        profile.setStudentId(studentId);
        profile.setDepartment(department);
        profile.setAcademicYear(dto.getAcademicYear());
        profile.setSemester(dto.getSemester());
        profile.setPhone(phone);
        studentProfileRepository.save(profile);
        user.setStudentProfile(profile);

        if (verificationRequired) {
            issueVerificationToken(user, TokenType.EMAIL_VERIFICATION);
        } else {
            notificationService.notifyUser(
                    user,
                    "Welcome to CampuSphere BCET",
                    "Your student account has been created. Explore upcoming BCET club events and register now.",
                    NotificationType.ACCOUNT,
                    "/events",
                    false
            );
        }

        auditService.log(user, "STUDENT_REGISTERED", "User", user.getId().toString(),
                "Student registered with ID " + studentId + " (" + department + ")", ipAddress);
        return user;
    }

    @Override
    @Transactional
    public void verifyStudentEmail(String tokenValue, String ipAddress) {
        EmailVerificationToken token = tokenRepository.findByTokenAndTokenType(tokenValue, TokenType.EMAIL_VERIFICATION)
                .orElseThrow(() -> new BusinessValidationException("Invalid verification token."));

        if (!token.isValid()) {
            throw new BusinessValidationException("This verification link has expired or has already been used.");
        }

        User user = token.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);

        token.setUsedAt(LocalDateTime.now());
        tokenRepository.save(token);

        notificationService.notifyUser(
                user,
                "Email Verified",
                "Your BCET CampuSphere account is now verified. You can register for events across all active clubs.",
                NotificationType.ACCOUNT,
                "/student/dashboard",
                false
        );

        auditService.log(user, "EMAIL_VERIFIED", "User", user.getId().toString(), "Student email verified", ipAddress);
    }

    @Override
    @Transactional
    public void resendVerificationEmail(String email, String ipAddress) {
        String normalized = email != null ? email.trim().toLowerCase(Locale.ROOT) : "";
        userRepository.findByEmailIgnoreCase(normalized).ifPresent(user -> {
            if (user.getRole() == UserRole.STUDENT && !user.isEmailVerified()) {
                issueVerificationToken(user, TokenType.EMAIL_VERIFICATION);
                auditService.log(user, "VERIFICATION_RESENT", "User", user.getId().toString(), "Verification email resent", ipAddress);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public EmailVerificationToken validateCoordinatorActivationToken(String tokenValue) {
        EmailVerificationToken token = tokenRepository.findByTokenAndTokenType(tokenValue, TokenType.COORDINATOR_ACTIVATION)
                .orElseThrow(() -> new BusinessValidationException("Invalid coordinator activation link."));
        if (!token.isValid()) {
            throw new BusinessValidationException("This coordinator activation link has expired or has already been used.");
        }
        return token;
    }

    @Override
    @Transactional
    public User activateCoordinatorAccount(CoordinatorActivationDto dto, String ipAddress) {
        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessValidationException("Password and confirmation password do not match.");
        }
        EmailVerificationToken token = validateCoordinatorActivationToken(dto.getToken());
        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setEmailVerified(true);
        user.setEnabled(true);
        user.setAccountLocked(false);
        user.setFailedLoginAttempts(0);
        user = userRepository.save(user);

        token.setUsedAt(LocalDateTime.now());
        tokenRepository.save(token);

        notificationService.notifyUser(
                user,
                "Coordinator Account Activated",
                "Your Chief Coordinator account is active. You may now manage your club profile, events, participants, and attendance.",
                NotificationType.ACCOUNT,
                "/coordinator/dashboard",
                false
        );

        auditService.log(user, "COORDINATOR_ACTIVATED", "User", user.getId().toString(), "Chief Coordinator activated account", ipAddress);
        return user;
    }

    @Override
    @Transactional
    public void changePassword(User user, PasswordChangeDto dto, String ipAddress) {
        if (!dto.getNewPassword().equals(dto.getConfirmPassword())) {
            throw new BusinessValidationException("New password and confirmation do not match.");
        }
        if (!passwordEncoder.matches(dto.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessValidationException("Current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(dto.getNewPassword()));
        userRepository.save(user);
        auditService.log(user, "PASSWORD_CHANGED", "User", user.getId().toString(), "User changed account password", ipAddress);
    }

    @Override
    @Transactional
    public String createCoordinatorActivationToken(User coordinatorUser) {
        return issueVerificationToken(coordinatorUser, TokenType.COORDINATOR_ACTIVATION);
    }

    private String issueVerificationToken(User user, TokenType type) {
        String tokenValue = UUID.randomUUID().toString().replace("-", "");
        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setToken(tokenValue);
        token.setTokenType(type);
        token.setExpiresAt(LocalDateTime.now().plusHours(type == TokenType.COORDINATOR_ACTIVATION ? 72 : 24));
        tokenRepository.save(token);

        String path = type == TokenType.COORDINATOR_ACTIVATION
                ? "/auth/activate-coordinator?token=" + tokenValue
                : "/auth/verify-email?token=" + tokenValue;
        String fullUrl = baseUrl + path;

        String subject = type == TokenType.COORDINATOR_ACTIVATION
                ? "[CampuSphere BCET] Activate Your Club Chief Coordinator Account"
                : "[CampuSphere BCET] Verify Your Student Email Address";
        String body = type == TokenType.COORDINATOR_ACTIVATION
                ? "Hello " + user.getFullName() + ",\n\nYour club onboarding request has been approved! Set your password and activate your Chief Coordinator account using the link below:\n" + fullUrl + "\n\nThis link expires in 72 hours."
                : "Hello " + user.getFullName() + ",\n\nWelcome to CampuSphere (BCET). Please verify your email address using the link below:\n" + fullUrl + "\n\nThis link expires in 24 hours.";

        emailService.sendEmail(user.getEmail(), subject, body);
        log.info("[AUTH-LINK] {} link for {}: {}", type, user.getEmail(), fullUrl);
        return fullUrl;
    }
}
