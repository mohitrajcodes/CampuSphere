package com.campussphere.controller;

import com.campussphere.dto.PasswordChangeDto;
import com.campussphere.dto.StudentProfileUpdateDto;
import com.campussphere.entity.EventRegistration;
import com.campussphere.entity.StudentProfile;
import com.campussphere.entity.User;
import com.campussphere.enums.AttendanceStatus;
import com.campussphere.enums.RegistrationStatus;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.RegistrationConflictException;
import com.campussphere.repository.AttendanceRepository;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.security.SecurityUtils;
import com.campussphere.service.*;
import com.campussphere.util.RequestIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/student")
public class StudentController {

    private final SecurityUtils securityUtils;
    private final EventService eventService;
    private final RegistrationService registrationService;
    private final UserService userService;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final EventRegistrationRepository registrationRepository;
    private final AttendanceRepository attendanceRepository;

    public StudentController(SecurityUtils securityUtils,
                             EventService eventService,
                             RegistrationService registrationService,
                             UserService userService,
                             AuthService authService,
                             NotificationService notificationService,
                             EventRegistrationRepository registrationRepository,
                             AttendanceRepository attendanceRepository) {
        this.securityUtils = securityUtils;
        this.eventService = eventService;
        this.registrationService = registrationService;
        this.userService = userService;
        this.authService = authService;
        this.notificationService = notificationService;
        this.registrationRepository = registrationRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        User student = securityUtils.getCurrentUser();
        List<EventRegistration> allRegs = registrationService.getStudentRegistrations(student.getId());
        List<EventRegistration> upcomingRegs = allRegs.stream()
                .filter(r -> r.getStatus() == RegistrationStatus.CONFIRMED
                        && !r.getEvent().getEventDate().isBefore(LocalDate.now()))
                .toList();

        model.addAttribute("student", student);
        model.addAttribute("profile", student.getStudentProfile());
        model.addAttribute("upcomingRegistrations", upcomingRegs);
        model.addAttribute("availableEvents", eventService.getUpcomingFeaturedEvents(6));
        model.addAttribute("recentNotifications", notificationService.getRecentNotifications(student.getId()));
        model.addAttribute("confirmedCount", registrationRepository.countByStudentIdAndStatus(student.getId(), RegistrationStatus.CONFIRMED));
        model.addAttribute("attendedCount", attendanceRepository.countByRegistrationStudentIdAndStatus(student.getId(), AttendanceStatus.PRESENT));
        return "student/dashboard";
    }

    @PostMapping("/events/{eventId}/register")
    public String registerForEvent(@PathVariable Long eventId,
                                   @RequestParam(required = false) String notes,
                                   HttpServletRequest request,
                                   RedirectAttributes redirectAttributes) {
        User student = securityUtils.getCurrentUser();
        try {
            EventRegistration reg = registrationService.registerStudentForEvent(
                    student, eventId, notes, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Registration confirmed! Reference ID: " + reg.getRegistrationReference());
            return "redirect:/student/registrations/" + reg.getId();
        } catch (RegistrationConflictException | BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/events/" + eventId;
        }
    }

    @GetMapping("/registrations")
    public String myRegistrations(Model model) {
        User student = securityUtils.getCurrentUser();
        List<EventRegistration> regs = registrationService.getStudentRegistrations(student.getId());
        model.addAttribute("registrations", regs);
        return "student/registrations";
    }

    @GetMapping("/registrations/{registrationId}")
    public String registrationConfirmation(@PathVariable Long registrationId, Model model) {
        User student = securityUtils.getCurrentUser();
        EventRegistration reg = registrationService.getRegistrationForStudent(student, registrationId);
        model.addAttribute("registration", reg);
        return "student/registration-detail";
    }

    @PostMapping("/registrations/{registrationId}/cancel")
    public String cancelRegistration(@PathVariable Long registrationId,
                                     @RequestParam(required = false) String reason,
                                     HttpServletRequest request,
                                     RedirectAttributes redirectAttributes) {
        User student = securityUtils.getCurrentUser();
        try {
            registrationService.cancelRegistration(student, registrationId, reason, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Your event registration has been cancelled.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/student/registrations";
    }

    @GetMapping("/profile")
    public String profilePage(Model model) {
        User student = securityUtils.getCurrentUser();
        StudentProfile profile = student.getStudentProfile();
        if (!model.containsAttribute("profileForm")) {
            StudentProfileUpdateDto dto = new StudentProfileUpdateDto();
            dto.setFullName(student.getFullName());
            if (profile != null) {
                dto.setDepartment(profile.getDepartment());
                dto.setAcademicYear(profile.getAcademicYear());
                dto.setSemester(profile.getSemester());
                dto.setPhone(profile.getPhone());
                dto.setBio(profile.getBio());
            }
            model.addAttribute("profileForm", dto);
        }
        if (!model.containsAttribute("passwordForm")) {
            model.addAttribute("passwordForm", new PasswordChangeDto());
        }
        model.addAttribute("student", student);
        model.addAttribute("profile", profile);
        return "student/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("profileForm") StudentProfileUpdateDto dto,
                                BindingResult bindingResult,
                                HttpServletRequest request,
                                RedirectAttributes redirectAttributes,
                                Model model) {
        User student = securityUtils.getCurrentUser();
        if (bindingResult.hasErrors()) {
            model.addAttribute("student", student);
            model.addAttribute("profile", student.getStudentProfile());
            model.addAttribute("passwordForm", new PasswordChangeDto());
            return "student/profile";
        }
        userService.updateStudentProfile(student, dto, RequestIpUtil.resolveClientIp(request));
        redirectAttributes.addFlashAttribute("successMessage", "Profile updated successfully.");
        return "redirect:/student/profile";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordChangeDto dto,
                                 BindingResult bindingResult,
                                 HttpServletRequest request,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please fill in all password fields (minimum 8 characters).");
            return "redirect:/student/profile";
        }
        User student = securityUtils.getCurrentUser();
        try {
            authService.changePassword(student, dto, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Password updated successfully.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/student/profile";
    }
}
