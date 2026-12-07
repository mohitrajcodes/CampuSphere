package com.campussphere.service.impl;

import com.campussphere.dto.AdminClubCreateDto;
import com.campussphere.dto.ClubOnboardingDto;
import com.campussphere.dto.ClubUpdateDto;
import com.campussphere.entity.Club;
import com.campussphere.entity.ClubOnboardingRequest;
import com.campussphere.entity.User;
import com.campussphere.enums.ClubStatus;
import com.campussphere.enums.NotificationType;
import com.campussphere.enums.OnboardingStatus;
import com.campussphere.enums.UserRole;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.notification.EmailService;
import com.campussphere.repository.ClubOnboardingRequestRepository;
import com.campussphere.repository.ClubRepository;
import com.campussphere.repository.UserRepository;
import com.campussphere.service.*;
import com.campussphere.util.InputSanitizer;
import com.campussphere.util.SlugUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ClubServiceImpl implements ClubService {

    private final ClubRepository clubRepository;
    private final ClubOnboardingRequestRepository onboardingRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final PlatformSettingService settingService;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public ClubServiceImpl(ClubRepository clubRepository,
                           ClubOnboardingRequestRepository onboardingRepository,
                           UserRepository userRepository,
                           FileStorageService fileStorageService,
                           PlatformSettingService settingService,
                           AuthService authService,
                           NotificationService notificationService,
                           EmailService emailService,
                           AuditService auditService,
                           PasswordEncoder passwordEncoder) {
        this.clubRepository = clubRepository;
        this.onboardingRepository = onboardingRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
        this.settingService = settingService;
        this.authService = authService;
        this.notificationService = notificationService;
        this.emailService = emailService;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Club> getActiveClubs() {
        return clubRepository.findByStatusOrderByNameAsc(ClubStatus.ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Club> getAllClubs() {
        return clubRepository.findAllWithCoordinator();
    }

    @Override
    @Transactional(readOnly = true)
    public Club getClubBySlug(String slug) {
        return clubRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Club not found."));
    }

    @Override
    @Transactional(readOnly = true)
    public Club getClubById(Long clubId) {
        return clubRepository.findById(clubId)
                .orElseThrow(() -> new ResourceNotFoundException("Club not found."));
    }

    @Override
    @Transactional(readOnly = true)
    public Club getClubForCoordinator(User coordinator) {
        if (coordinator == null || coordinator.getRole() != UserRole.CLUB_COORDINATOR) {
            throw new UnauthorizedActionException("Only approved Club Chief Coordinators can access club management.");
        }
        return clubRepository.findByCoordinatorId(coordinator.getId())
                .orElseThrow(() -> new UnauthorizedActionException("No club is assigned to your coordinator account."));
    }

    @Override
    @Transactional
    public ClubOnboardingRequest submitOnboardingRequest(ClubOnboardingDto dto, MultipartFile logoFile, String ipAddress) {
        String clubName = InputSanitizer.sanitizeText(dto.getClubName());
        String coordinatorEmail = InputSanitizer.sanitizeText(dto.getCoordinatorEmail()).toLowerCase(Locale.ROOT);

        if (!dto.getCoordinatorPassword().equals(dto.getCoordinatorConfirmPassword())) {
            throw new BusinessValidationException("Coordinator password and confirmation password do not match.");
        }
        if (clubRepository.existsByNameIgnoreCase(clubName)) {
            throw new BusinessValidationException("A club with this name already exists on CampuSphere.");
        }
        if (onboardingRepository.existsByClubNameIgnoreCaseAndStatus(clubName, OnboardingStatus.PENDING)) {
            throw new BusinessValidationException("An onboarding request for this club name is already pending review.");
        }
        if (onboardingRepository.existsByCoordinatorEmailIgnoreCaseAndStatus(coordinatorEmail, OnboardingStatus.PENDING)) {
            throw new BusinessValidationException("A pending onboarding request already exists for this coordinator email.");
        }
        userRepository.findByEmailIgnoreCase(coordinatorEmail).ifPresent(existing -> {
            if (existing.getRole() == UserRole.SUPER_ADMIN || existing.getRole() == UserRole.CLUB_COORDINATOR) {
                throw new BusinessValidationException("This email is already assigned to an administrative or coordinator account.");
            }
        });

        String logoPath = null;
        if (logoFile != null && !logoFile.isEmpty()) {
            logoPath = fileStorageService.storeImage(logoFile, "clubs");
        }

        ClubOnboardingRequest req = new ClubOnboardingRequest();
        req.setClubName(clubName);
        req.setShortDescription(InputSanitizer.sanitizeText(dto.getShortDescription()));
        req.setDescription(InputSanitizer.sanitizeText(dto.getDescription()));
        req.setLogoPath(logoPath);
        req.setWebsiteUrl(InputSanitizer.sanitizeHttpUrl(dto.getWebsiteUrl()));
        req.setInstagramUrl(InputSanitizer.sanitizeHttpUrl(dto.getInstagramUrl()));
        req.setLinkedinUrl(InputSanitizer.sanitizeHttpUrl(dto.getLinkedinUrl()));
        req.setGithubUrl(InputSanitizer.sanitizeHttpUrl(dto.getGithubUrl()));
        req.setOtherSocialUrl(InputSanitizer.sanitizeHttpUrl(dto.getOtherSocialUrl()));
        req.setCoordinatorName(InputSanitizer.sanitizeText(dto.getCoordinatorName()));
        req.setCoordinatorEmail(coordinatorEmail);
        req.setCoordinatorStudentId(InputSanitizer.sanitizeText(dto.getCoordinatorStudentId()).toUpperCase(Locale.ROOT));
        req.setCoordinatorPhone(InputSanitizer.sanitizeNullable(dto.getCoordinatorPhone()));
        req.setCoordinatorDepartment(InputSanitizer.sanitizeText(dto.getCoordinatorDepartment()));
        req.setCoordinatorPasswordHash(passwordEncoder.encode(dto.getCoordinatorPassword()));
        req.setStatus(OnboardingStatus.PENDING);

        req = onboardingRepository.save(req);

        auditService.logAnonymous(coordinatorEmail, "CLUB_ONBOARDING_SUBMITTED", "ClubOnboardingRequest",
                req.getId().toString(), "Club onboarding request submitted for " + clubName, ipAddress);

        // Notify Super Admins
        for (User admin : userRepository.findByRoleOrderByCreatedAtDesc(UserRole.SUPER_ADMIN)) {
            notificationService.notifyUser(
                    admin,
                    "New Club Onboarding Request: " + clubName,
                    "Submitted by " + req.getCoordinatorName() + " (" + coordinatorEmail + "). Review in Super Admin Dashboard.",
                    NotificationType.CLUB_APPROVAL,
                    "/admin/onboarding",
                    true
            );
        }

        return req;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClubOnboardingRequest> getAllOnboardingRequests() {
        return onboardingRepository.findAllByOrderByCreatedAtDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClubOnboardingRequest> getPendingOnboardingRequests() {
        return onboardingRepository.findByStatusOrderByCreatedAtDesc(OnboardingStatus.PENDING);
    }

    @Override
    @Transactional
    public Club approveOnboardingRequest(Long requestId, String reviewNotes, User superAdmin, String ipAddress) {
        ensureSuperAdmin(superAdmin);

        ClubOnboardingRequest req = onboardingRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding request not found."));

        if (req.getStatus() != OnboardingStatus.PENDING) {
            throw new BusinessValidationException("Only PENDING onboarding requests can be approved.");
        }

        int maxClubs = settingService.getIntSetting("max_active_clubs", 5);
        long activeCount = clubRepository.countByStatus(ClubStatus.ACTIVE);
        if (activeCount >= maxClubs) {
            throw new BusinessValidationException("Maximum active club limit (" + maxClubs + ") reached. Deactivate a club or adjust platform settings.");
        }

        if (clubRepository.existsByNameIgnoreCase(req.getClubName())) {
            throw new BusinessValidationException("A club named '" + req.getClubName() + "' already exists.");
        }

        User coordinatorUser = provisionOrPromoteCoordinator(
                req.getCoordinatorName(), req.getCoordinatorEmail(), req.getCoordinatorPasswordHash());

        Club club = new Club();
        club.setName(req.getClubName());
        club.setSlug(generateUniqueClubSlug(req.getClubName()));
        club.setShortDescription(req.getShortDescription());
        club.setDescription(req.getDescription());
        club.setLogoPath(req.getLogoPath());
        club.setWebsiteUrl(req.getWebsiteUrl());
        club.setInstagramUrl(req.getInstagramUrl());
        club.setLinkedinUrl(req.getLinkedinUrl());
        club.setGithubUrl(req.getGithubUrl());
        club.setOtherSocialUrl(req.getOtherSocialUrl());
        club.setCoordinator(coordinatorUser);
        club.setChiefCoordinatorName(req.getCoordinatorName());
        club.setChiefCoordinatorEmail(req.getCoordinatorEmail());
        club.setStatus(ClubStatus.ACTIVE);
        club.setApprovedBy(superAdmin);
        club.setApprovedAt(LocalDateTime.now());
        club = clubRepository.save(club);

        req.setStatus(OnboardingStatus.APPROVED);
        req.setReviewNotes(InputSanitizer.sanitizeNullable(reviewNotes));
        req.setReviewedBy(superAdmin);
        req.setReviewedAt(LocalDateTime.now());
        req.setCreatedClub(club);
        onboardingRepository.save(req);

        auditService.log(superAdmin, "CLUB_ONBOARDING_APPROVED", "Club", club.getId().toString(),
                "Approved club '" + club.getName() + "' with coordinator " + coordinatorUser.getEmail(), ipAddress);

        return club;
    }

    @Override
    @Transactional
    public ClubOnboardingRequest rejectOnboardingRequest(Long requestId, String reviewNotes, User superAdmin, String ipAddress) {
        ensureSuperAdmin(superAdmin);

        ClubOnboardingRequest req = onboardingRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Onboarding request not found."));

        if (req.getStatus() != OnboardingStatus.PENDING) {
            throw new BusinessValidationException("Only PENDING onboarding requests can be rejected.");
        }

        String sanitizedNotes = InputSanitizer.sanitizeNullable(reviewNotes);
        req.setStatus(OnboardingStatus.REJECTED);
        req.setReviewNotes(sanitizedNotes != null ? sanitizedNotes : "Request did not meet onboarding requirements.");
        req.setReviewedBy(superAdmin);
        req.setReviewedAt(LocalDateTime.now());
        req = onboardingRepository.save(req);

        emailService.sendEmail(
                req.getCoordinatorEmail(),
                "[CampuSphere BCET] Club Onboarding Request Update: " + req.getClubName(),
                "Hello " + req.getCoordinatorName() + ",\n\nYour onboarding request for '" + req.getClubName()
                        + "' was not approved at this time.\nReviewer notes: " + req.getReviewNotes()
        );

        auditService.log(superAdmin, "CLUB_ONBOARDING_REJECTED", "ClubOnboardingRequest", req.getId().toString(),
                "Rejected onboarding request for '" + req.getClubName() + "'", ipAddress);
        return req;
    }

    @Override
    @Transactional
    public Club createClubByAdmin(AdminClubCreateDto dto, MultipartFile logoFile, User superAdmin, String ipAddress) {
        ensureSuperAdmin(superAdmin);

        String clubName = InputSanitizer.sanitizeText(dto.getName());
        String coordinatorEmail = InputSanitizer.sanitizeText(dto.getChiefCoordinatorEmail()).toLowerCase(Locale.ROOT);

        int maxClubs = settingService.getIntSetting("max_active_clubs", 5);
        if (clubRepository.countByStatus(ClubStatus.ACTIVE) >= maxClubs) {
            throw new BusinessValidationException("Maximum active club limit (" + maxClubs + ") reached.");
        }
        if (clubRepository.existsByNameIgnoreCase(clubName)) {
            throw new BusinessValidationException("A club with this name already exists.");
        }

        User coordinatorUser = provisionOrPromoteCoordinator(
                InputSanitizer.sanitizeText(dto.getChiefCoordinatorName()), coordinatorEmail, null);

        String logoPath = null;
        if (logoFile != null && !logoFile.isEmpty()) {
            logoPath = fileStorageService.storeImage(logoFile, "clubs");
        }

        Club club = new Club();
        club.setName(clubName);
        club.setSlug(generateUniqueClubSlug(clubName));
        club.setShortDescription(InputSanitizer.sanitizeText(dto.getShortDescription()));
        club.setDescription(InputSanitizer.sanitizeText(dto.getDescription()));
        club.setLogoPath(logoPath);
        club.setWebsiteUrl(InputSanitizer.sanitizeHttpUrl(dto.getWebsiteUrl()));
        club.setInstagramUrl(InputSanitizer.sanitizeHttpUrl(dto.getInstagramUrl()));
        club.setLinkedinUrl(InputSanitizer.sanitizeHttpUrl(dto.getLinkedinUrl()));
        club.setGithubUrl(InputSanitizer.sanitizeHttpUrl(dto.getGithubUrl()));
        club.setOtherSocialUrl(InputSanitizer.sanitizeHttpUrl(dto.getOtherSocialUrl()));
        club.setCoordinator(coordinatorUser);
        club.setChiefCoordinatorName(InputSanitizer.sanitizeText(dto.getChiefCoordinatorName()));
        club.setChiefCoordinatorEmail(coordinatorEmail);
        club.setStatus(ClubStatus.ACTIVE);
        club.setApprovedBy(superAdmin);
        club.setApprovedAt(LocalDateTime.now());
        club = clubRepository.save(club);

        auditService.log(superAdmin, "CLUB_CREATED_BY_ADMIN", "Club", club.getId().toString(),
                "Super Admin configured club '" + club.getName() + "'", ipAddress);
        return club;
    }

    @Override
    @Transactional
    public Club updateClubProfile(User coordinator, ClubUpdateDto dto, MultipartFile logoFile, String ipAddress) {
        Club club = getClubForCoordinator(coordinator);

        String newName = InputSanitizer.sanitizeText(dto.getName());
        if (!club.getName().equalsIgnoreCase(newName) && clubRepository.existsByNameIgnoreCase(newName)) {
            throw new BusinessValidationException("Another club already uses this name.");
        }

        if (logoFile != null && !logoFile.isEmpty()) {
            String newLogo = fileStorageService.storeImage(logoFile, "clubs");
            fileStorageService.deleteIfExists(club.getLogoPath());
            club.setLogoPath(newLogo);
        }

        club.setName(newName);
        club.setShortDescription(InputSanitizer.sanitizeText(dto.getShortDescription()));
        club.setDescription(InputSanitizer.sanitizeText(dto.getDescription()));
        club.setWebsiteUrl(InputSanitizer.sanitizeHttpUrl(dto.getWebsiteUrl()));
        club.setInstagramUrl(InputSanitizer.sanitizeHttpUrl(dto.getInstagramUrl()));
        club.setLinkedinUrl(InputSanitizer.sanitizeHttpUrl(dto.getLinkedinUrl()));
        club.setGithubUrl(InputSanitizer.sanitizeHttpUrl(dto.getGithubUrl()));
        club.setOtherSocialUrl(InputSanitizer.sanitizeHttpUrl(dto.getOtherSocialUrl()));
        club = clubRepository.save(club);

        auditService.log(coordinator, "CLUB_UPDATED", "Club", club.getId().toString(),
                "Coordinator updated club profile for '" + club.getName() + "'", ipAddress);
        return club;
    }

    @Override
    @Transactional
    public Club toggleClubStatus(Long clubId, User superAdmin, String ipAddress) {
        ensureSuperAdmin(superAdmin);
        Club club = getClubById(clubId);

        if (club.getStatus() == ClubStatus.ACTIVE) {
            club.setStatus(ClubStatus.INACTIVE);
        } else {
            int maxClubs = settingService.getIntSetting("max_active_clubs", 5);
            if (clubRepository.countByStatus(ClubStatus.ACTIVE) >= maxClubs) {
                throw new BusinessValidationException("Maximum active club limit (" + maxClubs + ") reached.");
            }
            club.setStatus(ClubStatus.ACTIVE);
        }
        club = clubRepository.save(club);

        auditService.log(superAdmin, "CLUB_STATUS_CHANGED", "Club", club.getId().toString(),
                "Club '" + club.getName() + "' status changed to " + club.getStatus(), ipAddress);
        return club;
    }

    @Override
    @Transactional
    public void toggleCoordinatorAccess(Long clubId, User superAdmin, String ipAddress) {
        ensureSuperAdmin(superAdmin);
        Club club = getClubById(clubId);
        User coordinator = club.getCoordinator();
        if (coordinator == null) {
            throw new BusinessValidationException("This club has no assigned coordinator.");
        }
        coordinator.setEnabled(!coordinator.isEnabled());
        userRepository.save(coordinator);

        auditService.log(superAdmin, "COORDINATOR_ACCESS_TOGGLED", "User", coordinator.getId().toString(),
                "Coordinator " + coordinator.getEmail() + " enabled=" + coordinator.isEnabled(), ipAddress);
    }

    private User provisionOrPromoteCoordinator(String name, String email, String preSetPasswordHash) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User existing = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (existing != null) {
            if (existing.getRole() == UserRole.SUPER_ADMIN) {
                throw new BusinessValidationException("Super Admin email cannot be assigned as a Club Coordinator.");
            }
            if (existing.getRole() == UserRole.CLUB_COORDINATOR && clubRepository.findByCoordinatorId(existing.getId()).isPresent()) {
                throw new BusinessValidationException("This user is already Chief Coordinator of another club.");
            }
            existing.setRole(UserRole.CLUB_COORDINATOR);
            existing.setFullName(name);
            if (preSetPasswordHash != null && (!existing.isEmailVerified() || !existing.isEnabled())) {
                existing.setPasswordHash(preSetPasswordHash);
                existing.setEmailVerified(true);
                existing.setEnabled(true);
            }
            existing = userRepository.save(existing);

            if (!existing.isEmailVerified() || !existing.isEnabled()) {
                authService.createCoordinatorActivationToken(existing);
            } else {
                notificationService.notifyUser(
                        existing,
                        "Club Coordinator Privileges Activated",
                        "Your club onboarding request was approved! You can now log in and access your Club Coordinator Dashboard.",
                        NotificationType.CLUB_APPROVAL,
                        "/coordinator/dashboard",
                        true
                );
            }
            return existing;
        }

        User coordinator = new User();
        coordinator.setFullName(name);
        coordinator.setEmail(normalizedEmail);
        coordinator.setRole(UserRole.CLUB_COORDINATOR);
        if (preSetPasswordHash != null) {
            coordinator.setPasswordHash(preSetPasswordHash);
            coordinator.setEnabled(true);
            coordinator.setEmailVerified(true);
            coordinator = userRepository.save(coordinator);
            notificationService.notifyUser(
                    coordinator,
                    "Club Approved & Coordinator Account Ready",
                    "Your club onboarding request has been approved! Log in using your email and the password you set during club registration.",
                    NotificationType.CLUB_APPROVAL,
                    "/coordinator/dashboard",
                    true
            );
        } else {
            coordinator.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
            coordinator.setEnabled(false);
            coordinator.setEmailVerified(false);
            coordinator = userRepository.save(coordinator);
            authService.createCoordinatorActivationToken(coordinator);
        }
        return coordinator;
    }

    private String generateUniqueClubSlug(String clubName) {
        String base = SlugUtil.toSlug(clubName);
        String candidate = base;
        int suffix = 2;
        while (clubRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private void ensureSuperAdmin(User user) {
        if (user == null || user.getRole() != UserRole.SUPER_ADMIN) {
            throw new UnauthorizedActionException("Super Admin privileges are required.");
        }
    }
}
