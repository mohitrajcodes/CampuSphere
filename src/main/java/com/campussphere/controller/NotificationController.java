package com.campussphere.controller;

import com.campussphere.entity.User;
import com.campussphere.security.SecurityUtils;
import com.campussphere.service.NotificationService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/notifications")
public class NotificationController {

    private final SecurityUtils securityUtils;
    private final NotificationService notificationService;

    public NotificationController(SecurityUtils securityUtils, NotificationService notificationService) {
        this.securityUtils = securityUtils;
        this.notificationService = notificationService;
    }

    @GetMapping
    public String listNotifications(@RequestParam(defaultValue = "0") int page, Model model) {
        User user = securityUtils.getCurrentUser();
        model.addAttribute("notificationsPage", notificationService.getUserNotifications(user.getId(), PageRequest.of(Math.max(0, page), 20)));
        return "student/notifications";
    }

    @PostMapping("/{id}/read")
    public String markRead(@PathVariable Long id, @RequestHeader(value = "Referer", required = false) String referer) {
        User user = securityUtils.getCurrentUser();
        notificationService.markAsRead(id, user.getId());
        return "redirect:" + (referer != null && !referer.isBlank() ? referer : "/notifications");
    }

    @PostMapping("/read-all")
    public String markAllRead(@RequestHeader(value = "Referer", required = false) String referer) {
        User user = securityUtils.getCurrentUser();
        notificationService.markAllAsRead(user.getId());
        return "redirect:" + (referer != null && !referer.isBlank() ? referer : "/notifications");
    }
}
