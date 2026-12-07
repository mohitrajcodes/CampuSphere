package com.campussphere.controller;

import com.campussphere.entity.User;
import com.campussphere.security.SecurityUtils;
import com.campussphere.service.NotificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    private final SecurityUtils securityUtils;
    private final NotificationService notificationService;

    @Value("${app.institution.name:Bengal College of Engineering and Technology}")
    private String institutionName;

    public GlobalModelAdvice(SecurityUtils securityUtils, NotificationService notificationService) {
        this.securityUtils = securityUtils;
        this.notificationService = notificationService;
    }

    @ModelAttribute
    public void addGlobalAttributes(Model model) {
        model.addAttribute("institutionName", institutionName);
        User currentUser = securityUtils.getCurrentUserOptional().orElse(null);
        model.addAttribute("currentUser", currentUser);
        if (currentUser != null) {
            model.addAttribute("unreadNotifications", notificationService.countUnread(currentUser.getId()));
        } else {
            model.addAttribute("unreadNotifications", 0L);
        }
    }
}
