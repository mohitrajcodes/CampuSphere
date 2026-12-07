package com.campussphere.util;

import jakarta.servlet.http.HttpServletRequest;

public final class RequestIpUtil {

    private RequestIpUtil() {}

    public static String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "system";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
