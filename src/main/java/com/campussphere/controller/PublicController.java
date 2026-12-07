package com.campussphere.controller;

import com.campussphere.dto.ClubOnboardingDto;
import com.campussphere.entity.Club;
import com.campussphere.entity.Event;
import com.campussphere.entity.User;
import com.campussphere.enums.EventCategory;
import com.campussphere.enums.EventStatus;
import com.campussphere.enums.UserRole;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.security.SecurityUtils;
import com.campussphere.service.*;
import com.campussphere.util.RequestIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class PublicController {

    private final EventService eventService;
    private final ClubService clubService;
    private final UserService userService;
    private final RegistrationService registrationService;
    private final PlatformSettingService settingService;
    private final SecurityUtils securityUtils;

    public PublicController(EventService eventService,
                            ClubService clubService,
                            UserService userService,
                            RegistrationService registrationService,
                            PlatformSettingService settingService,
                            SecurityUtils securityUtils) {
        this.eventService = eventService;
        this.clubService = clubService;
        this.userService = userService;
        this.registrationService = registrationService;
        this.settingService = settingService;
        this.securityUtils = securityUtils;
    }

    @GetMapping("/")
    public String home(Model model) {
        List<Event> featuredEvents = eventService.getUpcomingFeaturedEvents(6);
        List<Club> activeClubs = clubService.getActiveClubs();
        model.addAttribute("featuredEvents", featuredEvents);
        model.addAttribute("allPreviewEvents", eventService.searchPublicEvents(null, null, null, null, PageRequest.of(0, 6)).getContent());
        model.addAttribute("clubs", activeClubs);
        model.addAttribute("stats", userService.getPublicPlatformStats());
        model.addAttribute("categories", EventCategory.values());
        return "public/index";
    }

    @GetMapping("/events")
    public String exploreEvents(@RequestParam(required = false) String search,
                                @RequestParam(required = false) EventCategory category,
                                @RequestParam(required = false) Long clubId,
                                @RequestParam(required = false) EventStatus status,
                                @RequestParam(defaultValue = "0") int page,
                                Model model) {
        Page<Event> eventsPage = eventService.searchPublicEvents(search, category, clubId, status, PageRequest.of(Math.max(0, page), 9));
        model.addAttribute("eventsPage", eventsPage);
        model.addAttribute("clubs", clubService.getActiveClubs());
        model.addAttribute("categories", EventCategory.values());
        model.addAttribute("publicStatuses", List.of(
                EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED,
                EventStatus.ONGOING, EventStatus.COMPLETED, EventStatus.CANCELLED));
        model.addAttribute("search", search);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("selectedClubId", clubId);
        model.addAttribute("selectedStatus", status);
        return "public/events";
    }

    @GetMapping("/events/{id}")
    public String eventDetails(@PathVariable Long id, Model model) {
        Event event = eventService.getPublicEventById(id);
        User user = securityUtils.getCurrentUserOptional().orElse(null);
        boolean alreadyRegistered = user != null
                && user.getRole() == UserRole.STUDENT
                && registrationService.isStudentRegisteredForEvent(event.getId(), user.getId());

        model.addAttribute("event", event);
        model.addAttribute("alreadyRegistered", alreadyRegistered);
        return "public/event-detail";
    }

    @GetMapping("/clubs")
    public String listClubs(Model model) {
        model.addAttribute("clubs", clubService.getActiveClubs());
        model.addAttribute("maxClubs", settingService.getIntSetting("max_active_clubs", 5));
        return "public/clubs";
    }

    @GetMapping("/clubs/register")
    public String showClubOnboardingForm(Model model) {
        if (!model.containsAttribute("onboardingForm")) {
            model.addAttribute("onboardingForm", new ClubOnboardingDto());
        }
        return "public/club-register";
    }

    @PostMapping("/clubs/register")
    public String submitClubOnboarding(@Valid @ModelAttribute("onboardingForm") ClubOnboardingDto dto,
                                       BindingResult bindingResult,
                                       @RequestParam(value = "logoFile", required = false) MultipartFile logoFile,
                                       HttpServletRequest request,
                                       RedirectAttributes redirectAttributes,
                                       Model model) {
        if (bindingResult.hasErrors()) {
            return "public/club-register";
        }
        try {
            clubService.submitOnboardingRequest(dto, logoFile, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Your club onboarding request has been submitted and is pending Super Admin review.");
            return "redirect:/clubs/register?submitted=true";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "public/club-register";
        }
    }

    @GetMapping("/clubs/{slug}")
    public String clubDetail(@PathVariable String slug, Model model) {
        Club club = clubService.getClubBySlug(slug);
        model.addAttribute("club", club);
        model.addAttribute("clubEvents", eventService.getPublicEventsByClub(club.getId()));
        return "public/club-detail";
    }

    @GetMapping("/about")
    public String about(Model model) {
        model.addAttribute("stats", userService.getPublicPlatformStats());
        return "public/about";
    }

    @GetMapping("/contact")
    public String contact(Model model) {
        model.addAttribute("supportEmail", settingService.getSetting("support_email", "support@bcet-campussphere.local"));
        return "public/contact";
    }

    @GetMapping("/errors/403")
    public String forbidden() {
        return "errors/403";
    }
}
