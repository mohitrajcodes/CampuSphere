package com.campussphere.controller;

import com.campussphere.dto.*;
import com.campussphere.entity.Club;
import com.campussphere.entity.EmailVerificationToken;
import com.campussphere.entity.Event;
import com.campussphere.entity.User;
import com.campussphere.enums.*;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.reporting.ReportExportService;
import com.campussphere.repository.AttendanceRepository;
import com.campussphere.repository.ClubOnboardingRequestRepository;
import com.campussphere.repository.EmailVerificationTokenRepository;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.security.SecurityUtils;
import com.campussphere.service.*;
import com.campussphere.util.RequestIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final SecurityUtils securityUtils;
    private final ClubService clubService;
    private final UserService userService;
    private final EventService eventService;
    private final AttendanceService attendanceService;
    private final ReportService reportService;
    private final ReportExportService reportExportService;
    private final AuditService auditService;
    private final PlatformSettingService settingService;
    private final ClubOnboardingRequestRepository onboardingRepository;
    private final EventRegistrationRepository registrationRepository;
    private final AttendanceRepository attendanceRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final AuthService authService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    public AdminController(SecurityUtils securityUtils,
                           ClubService clubService,
                           UserService userService,
                           EventService eventService,
                           AttendanceService attendanceService,
                           ReportService reportService,
                           ReportExportService reportExportService,
                           AuditService auditService,
                           PlatformSettingService settingService,
                           ClubOnboardingRequestRepository onboardingRepository,
                           EventRegistrationRepository registrationRepository,
                           AttendanceRepository attendanceRepository,
                           EmailVerificationTokenRepository tokenRepository,
                           AuthService authService) {
        this.securityUtils = securityUtils;
        this.clubService = clubService;
        this.userService = userService;
        this.eventService = eventService;
        this.attendanceService = attendanceService;
        this.reportService = reportService;
        this.reportExportService = reportExportService;
        this.auditService = auditService;
        this.settingService = settingService;
        this.onboardingRepository = onboardingRepository;
        this.registrationRepository = registrationRepository;
        this.attendanceRepository = attendanceRepository;
        this.tokenRepository = tokenRepository;
        this.authService = authService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        User admin = securityUtils.getCurrentUser();
        PlatformReportDto platformReport = reportService.generatePlatformReport(admin, null, null);
        model.addAttribute("report", platformReport);
        model.addAttribute("pendingOnboardingCount", onboardingRepository.countByStatus(OnboardingStatus.PENDING));
        model.addAttribute("recentAuditLogs", auditService.searchLogs(null, null, PageRequest.of(0, 8)).getContent());
        model.addAttribute("recentEvents", eventService.getAllEventsForAdmin().stream().limit(6).toList());
        return "admin/dashboard";
    }

    @GetMapping("/clubs")
    public String manageClubs(Model model) {
        var clubs = clubService.getAllClubs();
        model.addAttribute("clubs", clubs);
        model.addAttribute("maxClubs", settingService.getIntSetting("max_active_clubs", 5));
        model.addAttribute("mailEnabled", mailEnabled);
        model.addAttribute("activationLinks", buildClubActivationLinkMap(clubs));
        return "admin/clubs";
    }

    @GetMapping("/clubs/new")
    public String newClubForm(Model model) {
        if (!model.containsAttribute("clubForm")) {
            model.addAttribute("clubForm", new AdminClubCreateDto());
        }
        return "admin/club-form";
    }

    @PostMapping("/clubs")
    public String createClub(@Valid @ModelAttribute("clubForm") AdminClubCreateDto dto,
                             BindingResult bindingResult,
                             @RequestParam(value = "logoFile", required = false) MultipartFile logoFile,
                             HttpServletRequest request,
                             RedirectAttributes redirectAttributes,
                             Model model) {
        if (bindingResult.hasErrors()) {
            return "admin/club-form";
        }
        User admin = securityUtils.getCurrentUser();
        try {
            Club club = clubService.createClubByAdmin(dto, logoFile, admin, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Club '" + club.getName() + "' configured successfully.");
            attachActivationLinkFlash(club, redirectAttributes);
            return "redirect:/admin/clubs";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "admin/club-form";
        }
    }

    @PostMapping("/clubs/{clubId}/toggle-status")
    public String toggleClubStatus(@PathVariable Long clubId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        try {
            Club club = clubService.toggleClubStatus(clubId, admin, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Club '" + club.getName() + "' is now " + club.getStatus().getDisplayName() + ".");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/clubs";
    }

    @PostMapping("/clubs/{clubId}/toggle-coordinator")
    public String toggleCoordinatorAccess(@PathVariable Long clubId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        try {
            clubService.toggleCoordinatorAccess(clubId, admin, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Coordinator access status updated.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/clubs";
    }

    @PostMapping("/clubs/{clubId}/reissue-activation")
    public String reissueCoordinatorActivation(@PathVariable Long clubId,
                                               HttpServletRequest request,
                                               RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        Club club = clubService.getClubById(clubId);
        if (club.getCoordinator() == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "No coordinator assigned to this club.");
            return "redirect:/admin/clubs";
        }
        String link = authService.createCoordinatorActivationToken(club.getCoordinator());
        auditService.log(admin, "COORDINATOR_ACTIVATION_REISSUED", "Club", club.getId().toString(),
                "Reissued activation link for " + club.getCoordinator().getEmail(), RequestIpUtil.resolveClientIp(request));
        redirectAttributes.addFlashAttribute("successMessage", "Fresh activation link generated for " + club.getCoordinator().getEmail() + ".");
        if (!mailEnabled) {
            redirectAttributes.addFlashAttribute("generatedActivationLink", link);
        }
        return "redirect:/admin/clubs";
    }

    @GetMapping("/onboarding")
    public String onboardingRequests(Model model) {
        model.addAttribute("requests", clubService.getAllOnboardingRequests());
        model.addAttribute("mailEnabled", mailEnabled);
        model.addAttribute("activationLinks", buildClubActivationLinkMap(clubService.getAllClubs()));
        return "admin/onboarding";
    }

    @PostMapping("/onboarding/{requestId}/approve")
    public String approveOnboarding(@PathVariable Long requestId,
                                    @RequestParam(required = false) String reviewNotes,
                                    HttpServletRequest request,
                                    RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        try {
            Club club = clubService.approveOnboardingRequest(requestId, reviewNotes, admin, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Approved '" + club.getName() + "'! Coordinator activation instructions have been sent.");
            attachActivationLinkFlash(club, redirectAttributes);
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/onboarding";
    }

    private Map<Long, String> buildClubActivationLinkMap(java.util.List<Club> clubs) {
        Map<Long, String> links = new LinkedHashMap<>();
        if (mailEnabled) {
            return links;
        }
        for (Club club : clubs) {
            User coord = club.getCoordinator();
            if (coord != null && (!coord.isEmailVerified() || !coord.isEnabled())) {
                tokenRepository.findTopByUserIdAndTokenTypeAndUsedAtIsNullOrderByCreatedAtDesc(
                        coord.getId(), TokenType.COORDINATOR_ACTIVATION
                ).filter(EmailVerificationToken::isValid).ifPresent(t ->
                        links.put(club.getId(), "/auth/activate-coordinator?token=" + t.getToken())
                );
            }
        }
        return links;
    }

    private void attachActivationLinkFlash(Club club, RedirectAttributes redirectAttributes) {
        if (mailEnabled || club.getCoordinator() == null) {
            return;
        }
        tokenRepository.findTopByUserIdAndTokenTypeAndUsedAtIsNullOrderByCreatedAtDesc(
                club.getCoordinator().getId(), TokenType.COORDINATOR_ACTIVATION
        ).filter(EmailVerificationToken::isValid).ifPresent(t ->
                redirectAttributes.addFlashAttribute("generatedActivationLink", "/auth/activate-coordinator?token=" + t.getToken())
        );
    }

    @PostMapping("/onboarding/{requestId}/reject")
    public String rejectOnboarding(@PathVariable Long requestId,
                                   @RequestParam(required = false) String reviewNotes,
                                   HttpServletRequest request,
                                   RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        try {
            clubService.rejectOnboardingRequest(requestId, reviewNotes, admin, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Onboarding request rejected.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/onboarding";
    }

    @GetMapping("/students")
    public String manageStudents(@RequestParam(required = false) String search,
                                 @RequestParam(defaultValue = "0") int page,
                                 Model model) {
        model.addAttribute("studentsPage", userService.searchStudents(search, PageRequest.of(Math.max(0, page), 20, Sort.by("createdAt").descending())));
        model.addAttribute("search", search);
        return "admin/students";
    }

    @PostMapping("/students/{userId}/toggle-enabled")
    public String toggleStudentEnabled(@PathVariable Long userId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        userService.toggleUserEnabled(userId, admin, RequestIpUtil.resolveClientIp(request));
        redirectAttributes.addFlashAttribute("successMessage", "Student account status updated.");
        return "redirect:/admin/students";
    }

    @PostMapping("/students/{userId}/verify")
    public String verifyStudent(@PathVariable Long userId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        userService.verifyStudentManually(userId, admin, RequestIpUtil.resolveClientIp(request));
        redirectAttributes.addFlashAttribute("successMessage", "Student email verified manually.");
        return "redirect:/admin/students";
    }

    @GetMapping("/events")
    public String allEvents(@RequestParam(required = false) Long clubId,
                            @RequestParam(required = false) EventStatus status,
                            Model model) {
        var events = eventService.getAllEventsForAdmin().stream()
                .filter(e -> clubId == null || e.getClub().getId().equals(clubId))
                .filter(e -> status == null || e.getStatus() == status)
                .toList();
        model.addAttribute("events", events);
        model.addAttribute("clubs", clubService.getAllClubs());
        model.addAttribute("statuses", EventStatus.values());
        model.addAttribute("selectedClubId", clubId);
        model.addAttribute("selectedStatus", status);
        return "admin/events";
    }

    @PostMapping("/events/{eventId}/cancel")
    public String adminCancelEvent(@PathVariable Long eventId,
                                   @RequestParam(required = false) String reason,
                                   HttpServletRequest request,
                                   RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        try {
            eventService.cancelEvent(admin, eventId, reason, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Event cancelled.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/events";
    }

    @GetMapping("/events/{eventId}/participants")
    public String viewEventParticipants(@PathVariable Long eventId,
                                        @RequestParam(required = false) String search,
                                        @RequestParam(defaultValue = "0") int page,
                                        Model model) {
        User admin = securityUtils.getCurrentUser();
        Event event = eventService.getEventById(eventId);
        model.addAttribute("event", event);
        model.addAttribute("participantsPage", attendanceService.searchParticipants(
                admin, eventId, search, null, null, null, null, PageRequest.of(Math.max(0, page), 25)));
        model.addAttribute("summary", reportService.generateEventReport(admin, eventId, null));
        model.addAttribute("search", search);
        return "admin/event-participants";
    }

    @GetMapping("/registrations")
    public String monitorRegistrations(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("registrationsPage", registrationRepository.findAllWithDetails(PageRequest.of(Math.max(0, page), 25)));
        model.addAttribute("confirmedCount", registrationRepository.countByStatus(RegistrationStatus.CONFIRMED));
        model.addAttribute("presentCount", attendanceRepository.countByStatus(AttendanceStatus.PRESENT));
        return "admin/registrations";
    }

    @GetMapping("/reports")
    public String reports(@RequestParam(required = false) Long clubId,
                          @RequestParam(required = false) Long eventId,
                          @RequestParam(required = false) ReportStage stage,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate,
                          Model model) {
        User admin = securityUtils.getCurrentUser();
        PlatformReportDto platformReport = reportService.generatePlatformReport(admin, fromDate, toDate);
        ClubReportDto clubReport = clubId != null ? reportService.generateClubReport(admin, clubId, fromDate, toDate) : null;
        EventReportDto eventReport = eventId != null ? reportService.generateEventReport(admin, eventId, stage) : null;

        model.addAttribute("platformReport", platformReport);
        model.addAttribute("clubReport", clubReport);
        model.addAttribute("eventReport", eventReport);
        model.addAttribute("clubs", clubService.getAllClubs());
        model.addAttribute("events", eventService.getAllEventsForAdmin());
        model.addAttribute("stages", ReportStage.values());
        model.addAttribute("selectedClubId", clubId);
        model.addAttribute("selectedEventId", eventId);
        model.addAttribute("selectedStage", stage);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        return "admin/reports";
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportPlatformReport(@RequestParam(defaultValue = "platform") String scope,
                                                       @RequestParam(defaultValue = "pdf") String format,
                                                       @RequestParam(required = false) Long clubId,
                                                       @RequestParam(required = false) Long eventId,
                                                       @RequestParam(required = false) ReportStage stage,
                                                       @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
                                                       @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate) {
        User admin = securityUtils.getCurrentUser();
        if ("club".equalsIgnoreCase(scope) && clubId != null) {
            ClubReportDto clubReport = reportService.generateClubReport(admin, clubId, fromDate, toDate);
            if ("xlsx".equalsIgnoreCase(format)) {
                return buildAttachment(reportExportService.exportClubReportExcel(clubReport), "club-report.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            }
            return buildAttachment(reportExportService.exportClubReportPdf(clubReport), "club-report.pdf", MediaType.APPLICATION_PDF_VALUE);
        }
        if ("event".equalsIgnoreCase(scope) && eventId != null) {
            EventReportDto eventReport = reportService.generateEventReport(admin, eventId, stage);
            if ("xlsx".equalsIgnoreCase(format)) {
                return buildAttachment(reportExportService.exportEventReportExcel(eventReport), "event-report.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            }
            if ("csv".equalsIgnoreCase(format)) {
                return buildAttachment(reportExportService.exportParticipantsCsv(eventReport.participants()), "event-participants.csv",
                        "text/csv; charset=UTF-8");
            }
            return buildAttachment(reportExportService.exportEventReportPdf(eventReport), "event-report.pdf", MediaType.APPLICATION_PDF_VALUE);
        }

        PlatformReportDto report = reportService.generatePlatformReport(admin, fromDate, toDate);
        if ("xlsx".equalsIgnoreCase(format)) {
            return buildAttachment(reportExportService.exportPlatformReportExcel(report), "campussphere-platform-report.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        }
        if ("csv".equalsIgnoreCase(format)) {
            return buildAttachment(reportExportService.exportPlatformReportCsv(report), "campussphere-platform-report.csv",
                    "text/csv; charset=UTF-8");
        }
        return buildAttachment(reportExportService.exportPlatformReportPdf(report), "campussphere-platform-report.pdf", MediaType.APPLICATION_PDF_VALUE);
    }

    @GetMapping("/audit-logs")
    public String auditLogs(@RequestParam(required = false) String action,
                            @RequestParam(required = false) String search,
                            @RequestParam(defaultValue = "0") int page,
                            Model model) {
        model.addAttribute("logsPage", auditService.searchLogs(action, search, PageRequest.of(Math.max(0, page), 30)));
        model.addAttribute("action", action);
        model.addAttribute("search", search);
        return "admin/audit-logs";
    }

    @GetMapping("/settings")
    public String platformSettings(Model model) {
        model.addAttribute("settings", settingService.getAllSettings());
        return "admin/settings";
    }

    @PostMapping("/settings")
    public String updateSettings(@RequestParam Map<String, String> allParams,
                                 HttpServletRequest request,
                                 RedirectAttributes redirectAttributes) {
        User admin = securityUtils.getCurrentUser();
        Map<String, String> updates = new LinkedHashMap<>();
        for (String key : new String[]{
                "allowed_email_domains",
                "approved_email_addresses",
                "student_email_verification_required",
                "max_active_clubs",
                "registration_reference_prefix",
                "allow_registration_cancellation",
                "support_email"
        }) {
            if (allParams.containsKey(key)) {
                updates.put(key, allParams.get(key));
            }
        }
        settingService.updateSettings(updates, admin);
        auditService.log(admin, "PLATFORM_SETTINGS_UPDATED", "PlatformSetting", "global",
                "Updated platform settings: " + updates.keySet(), RequestIpUtil.resolveClientIp(request));
        redirectAttributes.addFlashAttribute("successMessage", "Platform settings saved.");
        return "redirect:/admin/settings";
    }

    private ResponseEntity<byte[]> buildAttachment(byte[] data, String filename, String contentType) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(data);
    }
}
