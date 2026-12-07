package com.campussphere.controller;

import com.campussphere.dto.CoordinatorActivationDto;
import com.campussphere.dto.StudentRegistrationDto;
import com.campussphere.entity.EmailVerificationToken;
import com.campussphere.entity.User;
import com.campussphere.enums.TokenType;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.repository.EmailVerificationTokenRepository;
import com.campussphere.repository.UserRepository;
import com.campussphere.service.AuthService;
import com.campussphere.service.PlatformSettingService;
import com.campussphere.util.RequestIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final PlatformSettingService settingService;
    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    public AuthController(AuthService authService,
                          PlatformSettingService settingService,
                          EmailVerificationTokenRepository tokenRepository,
                          UserRepository userRepository) {
        this.authService = authService;
        this.settingService = settingService;
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            Model model) {
        if ("locked".equals(error)) {
            model.addAttribute("errorMessage", "Your account is temporarily locked due to multiple failed login attempts. Please try again later.");
        } else if ("unverified".equals(error)) {
            model.addAttribute("errorMessage", "Your email address is not verified or your account is disabled. Check your verification link.");
            model.addAttribute("showResendVerification", true);
        } else if (error != null) {
            model.addAttribute("errorMessage", "Invalid email address or password.");
        }
        if (logout != null) {
            model.addAttribute("successMessage", "You have been logged out securely.");
        }
        return "auth/login";
    }

    @GetMapping("/register")
    public String showRegistrationForm(Model model) {
        if (!model.containsAttribute("studentForm")) {
            model.addAttribute("studentForm", new StudentRegistrationDto());
        }
        model.addAttribute("allowedDomains", settingService.getSetting("allowed_email_domains", ""));
        model.addAttribute("verificationRequired", settingService.getBooleanSetting("student_email_verification_required", true));
        return "auth/register";
    }

    @PostMapping("/register")
    public String registerStudent(@Valid @ModelAttribute("studentForm") StudentRegistrationDto dto,
                                  BindingResult bindingResult,
                                  HttpServletRequest request,
                                  RedirectAttributes redirectAttributes,
                                  Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("allowedDomains", settingService.getSetting("allowed_email_domains", ""));
            model.addAttribute("verificationRequired", settingService.getBooleanSetting("student_email_verification_required", true));
            return "auth/register";
        }
        try {
            User user = authService.registerStudent(dto, RequestIpUtil.resolveClientIp(request));
            String msg = user.isEmailVerified()
                    ? "Registration successful! You can now log in with your credentials."
                    : "Registration successful! A verification link has been issued to " + user.getEmail() + ". Please verify your email before logging in.";
            redirectAttributes.addFlashAttribute("successMessage", msg);
            if (!mailEnabled && !user.isEmailVerified()) {
                tokenRepository.findTopByUserIdAndTokenTypeAndUsedAtIsNullOrderByCreatedAtDesc(
                        user.getId(), TokenType.EMAIL_VERIFICATION
                ).filter(EmailVerificationToken::isValid).ifPresent(t ->
                        redirectAttributes.addFlashAttribute("generatedVerificationLink", "/auth/verify-email?token=" + t.getToken())
                );
            }
            return "redirect:/auth/login";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("allowedDomains", settingService.getSetting("allowed_email_domains", ""));
            model.addAttribute("verificationRequired", settingService.getBooleanSetting("student_email_verification_required", true));
            return "auth/register";
        }
    }

    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam String token,
                              HttpServletRequest request,
                              RedirectAttributes redirectAttributes) {
        try {
            authService.verifyStudentEmail(token, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage", "Your email has been verified! You may now log in.");
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/auth/login";
    }

    @PostMapping("/resend-verification")
    public String resendVerification(@RequestParam String email,
                                     HttpServletRequest request,
                                     RedirectAttributes redirectAttributes) {
        authService.resendVerificationEmail(email, RequestIpUtil.resolveClientIp(request));
        redirectAttributes.addFlashAttribute("successMessage",
                "If an unverified student account exists for that email, a fresh verification link has been sent.");
        if (!mailEnabled && email != null) {
            userRepository.findByEmailIgnoreCase(email.trim()).ifPresent(user -> {
                if (!user.isEmailVerified()) {
                    tokenRepository.findTopByUserIdAndTokenTypeAndUsedAtIsNullOrderByCreatedAtDesc(
                            user.getId(), TokenType.EMAIL_VERIFICATION
                    ).filter(EmailVerificationToken::isValid).ifPresent(t ->
                            redirectAttributes.addFlashAttribute("generatedVerificationLink", "/auth/verify-email?token=" + t.getToken())
                    );
                }
            });
        }
        return "redirect:/auth/login";
    }

    @GetMapping("/activate-coordinator")
    public String showCoordinatorActivation(@RequestParam String token, Model model, RedirectAttributes redirectAttributes) {
        try {
            EmailVerificationToken verificationToken = authService.validateCoordinatorActivationToken(token);
            CoordinatorActivationDto dto = new CoordinatorActivationDto();
            dto.setToken(token);
            model.addAttribute("activationForm", dto);
            model.addAttribute("coordinatorEmail", verificationToken.getUser().getEmail());
            model.addAttribute("coordinatorName", verificationToken.getUser().getFullName());
            return "auth/activate-coordinator";
        } catch (BusinessValidationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/auth/login";
        }
    }

    @PostMapping("/activate-coordinator")
    public String activateCoordinator(@Valid @ModelAttribute("activationForm") CoordinatorActivationDto dto,
                                      BindingResult bindingResult,
                                      HttpServletRequest request,
                                      RedirectAttributes redirectAttributes,
                                      Model model) {
        if (bindingResult.hasErrors()) {
            return "auth/activate-coordinator";
        }
        try {
            authService.activateCoordinatorAccount(dto, RequestIpUtil.resolveClientIp(request));
            redirectAttributes.addFlashAttribute("successMessage",
                    "Coordinator account activated! Log in to access your Club Coordinator Dashboard.");
            return "redirect:/auth/login";
        } catch (BusinessValidationException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "auth/activate-coordinator";
        }
    }
}
