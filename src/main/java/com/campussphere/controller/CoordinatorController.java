package com.campussphere.controller;

import com.campussphere.dto.*;
import com.campussphere.entity.Club;
import com.campussphere.entity.Event;
import com.campussphere.entity.User;
import com.campussphere.enums.*;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.reporting.ReportExportService;
import com.campussphere.repository.AttendanceRepository;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.repository.EventRepository;
import com.campussphere.security.SecurityUtils;
import com.campussphere.service.*;
import com.campussphere.util.RequestIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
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
import java.util.EnumSet;
import java.util.List;

@Controller
@RequestMapping("/coordinator")
public class CoordinatorController {

    private final SecurityUtils securityUtils;
    private final ClubService clubService;
    private final EventService eventService;
    private final AttendanceService attendanceService;
    private final ReportService reportService;
    private final ReportExportService reportExportService;
    private final AuthService authService;
    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final AttendanceRepository attendanceRepository;

    public CoordinatorController(SecurityUtils securityUtils,
                                 ClubService clubService,
                                 EventService eventService,
                                 AttendanceService attendanceService,
                                 ReportService reportService,
                                 ReportExportService reportExportService,
                                 AuthService authService,
                                 EventRepository eventRepository,
                                 EventRegistrationRepository registrationRepository,
                                 AttendanceRepository attendanceRepository) {
        this.securityUtils = securityUtils;
        this.clubService = clubService;
        this.eventService = eventService;
        this.attendanceService = attendanceService;
        this.reportService = reportService;
        this.reportExportService = reportExportService;
        this.authService = authService;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        List<Event> clubEvents = eventService.getEventsForCoordinator(coordinator);

        model.addAttribute("club", club);
        model.addAttribute("events", clubEvents);
        model.addAttribute("totalEvents", eventRepository.countByClubId(club.getId()));
        model.addAttribute("draftEvents", eventRepository.countByClubIdAndStatus(club.getId(), EventStatus.DRAFT));
        model.addAttribute("openEvents", eventRepository.countByClubIdAndStatusIn(club.getId(),
                EnumSet.of(EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN, EventStatus.ONGOING)));
        model.addAttribute("totalRegistrations", registrationRepository.countByEventClubIdAndStatus(club.getId(), RegistrationStatus.CONFIRMED));
        model.addAttribute("totalPresent", attendanceRepository.countByRegistrationEventClubIdAndStatus(club.getId(), AttendanceStatus.PRESENT));
        return "coordinator/dashboard";
    }

    @GetMapping("/club")
    public String clubProfile(Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        if (!model.containsAttribute("clubForm")) {
            ClubUpdateDto dto = new ClubUpdateDto();
            dto.setName(club.getName());
            dto.setShortDescription(club.getShortDescription());
            dto.setDescription(club.getDescription());
            dto.setWebsiteUrl(club.getWebsiteUrl());
            dto.setInstagramUrl(club.getInstagramUrl());
            dto.setLinkedinUrl(club.getLinkedinUrl());
            dto.setGithubUrl(club.getGithubUrl());
            dto.setOtherSocialUrl(club.getOtherSocialUrl());
            model.addAttribute("clubForm", dto);
        }
        model.addAttribute("club", club);
        return "coordinator/club-profile";
    }

    @PostMapping("/club")
    public String updateClubProfile(@Valid @ModelAttribute("clubForm") ClubUpdateDto dto,
                                    BindingResult bindingResult,
                                    @RequestParam(value = "logoFile", required = false) MultipartFile logoFile,
                                    HttpServletRequest request,
                                    RedirectAttributes redirectAttributes,
                                    Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        if (bindingResult.hasErrors()) {
            model.addAttribute("club", club);
            return "coordinator/club-profile";
        }
        try {
            clubService.updateClubProfile(coordinator, dto, logoFile, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Club profile updated successfully.");
            return "redirect:/coordinator/club";
        } catch (BusinessValidationException ex) {
            model.addAttribute("club", club);
            model.addAttribute("errorMessage", ex.getMessage());
            return "coordinator/club-profile";
        }
    }

    @GetMapping("/events")
    public String listEvents(@RequestParam(required = false) EventStatus status, Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        List<Event> events = eventService.getEventsForCoordinator(coordinator);
        if (status != null) {
            events = events.stream().filter(e -> e.getStatus() == status).toList();
        }
        model.addAttribute("club", club);
        model.addAttribute("events", events);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("allStatuses", EventStatus.values());
        return "coordinator/events";
    }

    @GetMapping("/events/new")
    public String newEventForm(Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        if (!model.containsAttribute("eventForm")) {
            EventFormDto dto = new EventFormDto();
            dto.setStatus(EventStatus.DRAFT);
            dto.setEventType(EventType.OFFLINE);
            dto.setCategory(EventCategory.TECHNICAL);
            model.addAttribute("eventForm", dto);
        }
        populateEventFormMeta(model, club, false);
        return "coordinator/event-form";
    }

    @PostMapping("/events")
    public String createEvent(@Valid @ModelAttribute("eventForm") EventFormDto dto,
                              BindingResult bindingResult,
                              @RequestParam(value = "posterFile", required = false) MultipartFile posterFile,
                              HttpServletRequest request,
                              RedirectAttributes redirectAttributes,
                              Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        if (bindingResult.hasErrors()) {
            populateEventFormMeta(model, club, false);
            return "coordinator/event-form";
        }
        try {
            Event created = eventService.createEvent(coordinator, dto, posterFile, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Event '" + created.getTitle() + "' created (" + created.getStatus().getDisplayName() + ").");
            return "redirect:/coordinator/events";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateEventFormMeta(model, club, false);
            return "coordinator/event-form";
        }
    }

    @GetMapping("/events/{eventId}/edit")
    public String editEventForm(@PathVariable Long eventId, Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        Event event = eventService.getEventForCoordinator(coordinator, eventId);
        if (!model.containsAttribute("eventForm")) {
            model.addAttribute("eventForm", eventService.toFormDto(event));
        }
        model.addAttribute("event", event);
        populateEventFormMeta(model, club, true);
        return "coordinator/event-form";
    }

    @PostMapping("/events/{eventId}")
    public String updateEvent(@PathVariable Long eventId,
                              @Valid @ModelAttribute("eventForm") EventFormDto dto,
                              BindingResult bindingResult,
                              @RequestParam(value = "posterFile", required = false) MultipartFile posterFile,
                              HttpServletRequest request,
                              RedirectAttributes redirectAttributes,
                              Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        Event existing = eventService.getEventForCoordinator(coordinator, eventId);
        if (bindingResult.hasErrors()) {
            model.addAttribute("event", existing);
            populateEventFormMeta(model, club, true);
            return "coordinator/event-form";
        }
        try {
            eventService.updateEvent(coordinator, eventId, dto, posterFile, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Event updated successfully.");
            return "redirect:/coordinator/events";
        } catch (BusinessValidationException ex) {
            model.addAttribute("event", existing);
            model.addAttribute("errorMessage", ex.getMessage());
            populateEventFormMeta(model, club, true);
            return "coordinator/event-form";
        }
    }

    @PostMapping("/events/{eventId}/publish")
    public String publishEvent(@PathVariable Long eventId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User coordinator = securityUtils.getCurrentUser();
        try {
            eventService.publishEvent(coordinator, eventId, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Event published successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/events";
    }

    @PostMapping("/events/{eventId}/close-registration")
    public String closeRegistration(@PathVariable Long eventId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User coordinator = securityUtils.getCurrentUser();
        try {
            eventService.closeRegistration(coordinator, eventId, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Registrations closed for event.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/events";
    }

    @PostMapping("/events/{eventId}/reopen-registration")
    public String reopenRegistration(@PathVariable Long eventId, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        User coordinator = securityUtils.getCurrentUser();
        try {
            eventService.reopenRegistration(coordinator, eventId, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Registrations opened for event.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/events";
    }

    @PostMapping("/events/{eventId}/cancel")
    public String cancelEvent(@PathVariable Long eventId,
                              @RequestParam(required = false) String reason,
                              HttpServletRequest request,
                              RedirectAttributes redirectAttributes) {
        User coordinator = securityUtils.getCurrentUser();
        try {
            eventService.cancelEvent(coordinator, eventId, reason, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Event cancelled and registered students notified.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/events";
    }

    @GetMapping("/events/{eventId}/participants")
    public String eventParticipants(@PathVariable Long eventId,
                                    @RequestParam(required = false) String search,
                                    @RequestParam(required = false) String department,
                                    @RequestParam(required = false) Integer academicYear,
                                    @RequestParam(required = false) RegistrationStatus registrationStatus,
                                    @RequestParam(required = false) AttendanceStatus attendanceStatus,
                                    @RequestParam(defaultValue = "desc") String sortDir,
                                    @RequestParam(defaultValue = "0") int page,
                                    Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Event event = eventService.getEventForCoordinator(coordinator, eventId);
        Sort sort = "asc".equalsIgnoreCase(sortDir)
                ? Sort.by("registeredAt").ascending()
                : Sort.by("registeredAt").descending();

        Page<ParticipantDto> participantsPage = attendanceService.searchParticipants(
                coordinator, eventId, search, department, academicYear, registrationStatus, attendanceStatus,
                PageRequest.of(Math.max(0, page), 20, sort));

        EventReportDto summary = reportService.generateEventReport(coordinator, eventId, null);

        model.addAttribute("event", event);
        model.addAttribute("participantsPage", participantsPage);
        model.addAttribute("summary", summary);
        model.addAttribute("search", search);
        model.addAttribute("department", department);
        model.addAttribute("academicYear", academicYear);
        model.addAttribute("registrationStatus", registrationStatus);
        model.addAttribute("attendanceStatus", attendanceStatus);
        model.addAttribute("sortDir", sortDir);
        model.addAttribute("registrationStatuses", RegistrationStatus.values());
        model.addAttribute("attendanceStatuses", AttendanceStatus.values());
        return "coordinator/participants";
    }

    @PostMapping("/events/{eventId}/attendance")
    public String markSingleAttendance(@PathVariable Long eventId,
                                       @RequestParam Long registrationId,
                                       @RequestParam AttendanceStatus status,
                                       @RequestParam(required = false) String remarks,
                                       HttpServletRequest request,
                                       RedirectAttributes redirectAttributes) {
        User coordinator = securityUtils.getCurrentUser();
        try {
            attendanceService.markAttendance(coordinator, registrationId, status, remarks, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Attendance updated to " + status.getDisplayName() + ".");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/events/" + eventId + "/participants";
    }

    @PostMapping("/events/{eventId}/attendance/bulk")
    public String bulkMarkAttendance(@PathVariable Long eventId,
                                     @RequestParam(value = "registrationIds", required = false) List<Long> registrationIds,
                                     @RequestParam AttendanceStatus status,
                                     HttpServletRequest request,
                                     RedirectAttributes redirectAttributes) {
        User coordinator = securityUtils.getCurrentUser();
        try {
            attendanceService.bulkMarkAttendance(coordinator, eventId, registrationIds, status, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Bulk attendance updated successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/events/" + eventId + "/participants";
    }

    @GetMapping("/events/{eventId}/participants/export")
    public ResponseEntity<byte[]> exportParticipants(@PathVariable Long eventId,
                                                     @RequestParam(defaultValue = "csv") String format,
                                                     @RequestParam(required = false) String search,
                                                     @RequestParam(required = false) String department,
                                                     @RequestParam(required = false) Integer academicYear,
                                                     @RequestParam(required = false) RegistrationStatus registrationStatus,
                                                     @RequestParam(required = false) AttendanceStatus attendanceStatus) {
        User coordinator = securityUtils.getCurrentUser();
        Event event = eventService.getEventForCoordinator(coordinator, eventId);
        if ("xlsx".equalsIgnoreCase(format)) {
            EventReportDto report = reportService.generateEventReport(coordinator, eventId, null);
            return buildAttachment(reportExportService.exportEventReportExcel(report),
                    "event-" + event.getSlug() + "-participants.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        }
        if ("pdf".equalsIgnoreCase(format)) {
            EventReportDto report = reportService.generateEventReport(coordinator, eventId, null);
            return buildAttachment(reportExportService.exportEventReportPdf(report),
                    "event-" + event.getSlug() + "-report.pdf",
                    MediaType.APPLICATION_PDF_VALUE);
        }
        List<ParticipantDto> filtered = attendanceService.getAllParticipantsFiltered(
                coordinator, eventId, search, department, academicYear, registrationStatus, attendanceStatus);
        return buildAttachment(reportExportService.exportParticipantsCsv(filtered),
                "event-" + event.getSlug() + "-participants.csv",
                "text/csv; charset=UTF-8");
    }

    @GetMapping("/reports")
    public String reports(@RequestParam(required = false) Long eventId,
                          @RequestParam(required = false) ReportStage stage,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate,
                          Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        List<Event> clubEvents = eventService.getEventsForCoordinator(coordinator);

        ClubReportDto clubReport = reportService.generateClubReport(coordinator, club.getId(), fromDate, toDate);
        EventReportDto eventReport = null;
        if (eventId != null) {
            eventReport = reportService.generateEventReport(coordinator, eventId, stage);
        } else if (!clubEvents.isEmpty()) {
            eventReport = reportService.generateEventReport(coordinator, clubEvents.get(0).getId(), stage);
        }

        model.addAttribute("club", club);
        model.addAttribute("clubEvents", clubEvents);
        model.addAttribute("clubReport", clubReport);
        model.addAttribute("eventReport", eventReport);
        model.addAttribute("selectedEventId", eventReport != null ? eventReport.eventId() : eventId);
        model.addAttribute("selectedStage", stage);
        model.addAttribute("stages", ReportStage.values());
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        return "coordinator/reports";
    }

    @GetMapping("/reports/club/export")
    public ResponseEntity<byte[]> exportClubReport(@RequestParam(defaultValue = "pdf") String format,
                                                   @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate fromDate,
                                                   @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate toDate) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        ClubReportDto report = reportService.generateClubReport(coordinator, club.getId(), fromDate, toDate);
        if ("xlsx".equalsIgnoreCase(format)) {
            return buildAttachment(reportExportService.exportClubReportExcel(report),
                    "club-" + club.getSlug() + "-report.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        }
        return buildAttachment(reportExportService.exportClubReportPdf(report),
                "club-" + club.getSlug() + "-report.pdf",
                MediaType.APPLICATION_PDF_VALUE);
    }

    @GetMapping("/reports/event/{eventId}/export")
    public ResponseEntity<byte[]> exportEventReport(@PathVariable Long eventId,
                                                    @RequestParam(defaultValue = "pdf") String format,
                                                    @RequestParam(required = false) ReportStage stage) {
        User coordinator = securityUtils.getCurrentUser();
        EventReportDto report = reportService.generateEventReport(coordinator, eventId, stage);
        if ("xlsx".equalsIgnoreCase(format)) {
            return buildAttachment(reportExportService.exportEventReportExcel(report),
                    "event-" + eventId + "-report.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        }
        if ("csv".equalsIgnoreCase(format)) {
            return buildAttachment(reportExportService.exportParticipantsCsv(report.participants()),
                    "event-" + eventId + "-participants.csv",
                    "text/csv; charset=UTF-8");
        }
        return buildAttachment(reportExportService.exportEventReportPdf(report),
                "event-" + eventId + "-report.pdf",
                MediaType.APPLICATION_PDF_VALUE);
    }

    @GetMapping("/settings")
    public String settings(Model model) {
        User coordinator = securityUtils.getCurrentUser();
        Club club = clubService.getClubForCoordinator(coordinator);
        model.addAttribute("coordinator", coordinator);
        model.addAttribute("club", club);
        model.addAttribute("passwordForm", new PasswordChangeDto());
        return "coordinator/settings";
    }

    @PostMapping("/settings/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordChangeDto dto,
                                 BindingResult bindingResult,
                                 HttpServletRequest request,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please fill in valid passwords (min 8 chars).");
            return "redirect:/coordinator/settings";
        }
        User coordinator = securityUtils.getCurrentUser();
        try {
            authService.changePassword(coordinator, dto, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Password updated successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/coordinator/settings";
    }

    private void populateEventFormMeta(Model model, Club club, boolean isEdit) {
        model.addAttribute("club", club);
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("categories", EventCategory.values());
        model.addAttribute("eventTypes", EventType.values());
        model.addAttribute("availableStatuses", isEdit
                ? EventStatus.values()
                : new EventStatus[]{EventStatus.DRAFT, EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN});
    }

    private ResponseEntity<byte[]> buildAttachment(byte[] data, String filename, String contentType) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(data);
    }
}
