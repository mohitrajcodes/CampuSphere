package com.campussphere.security;

import com.campussphere.util.RequestIpUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    private final LoginAttemptService loginAttemptService;

    public CustomAuthenticationFailureHandler(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
                                        HttpServletResponse response,
                                        AuthenticationException exception) throws IOException, ServletException {
        String email = request.getParameter("email");
        loginAttemptService.loginFailed(email, RequestIpUtil.resolveClientIp(request), exception.getMessage());

        String errorCode = "invalid";
        if (exception instanceof LockedException) {
            errorCode = "locked";
        } else if (exception instanceof DisabledException) {
            errorCode = "unverified";
        }
        setDefaultFailureUrl("/auth/login?error=" + errorCode);
        super.onAuthenticationFailure(request, response, exception);
    }
}
