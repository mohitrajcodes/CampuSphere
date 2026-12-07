package com.campussphere.util;

import java.util.regex.Pattern;

public final class InputSanitizer {

    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");
    private static final Pattern CONTROL_CHAR_PATTERN = Pattern.compile("[\\p{Cntrl}&&[^\r\n\t]]");

    private InputSanitizer() {}

    public static String sanitizeText(String input) {
        if (input == null) {
            return null;
        }
        String cleaned = CONTROL_CHAR_PATTERN.matcher(input).replaceAll("");
        cleaned = HTML_TAG_PATTERN.matcher(cleaned).replaceAll("");
        return cleaned.trim();
    }

    public static String sanitizeNullable(String input) {
        String cleaned = sanitizeText(input);
        return (cleaned == null || cleaned.isEmpty()) ? null : cleaned;
    }

    public static String sanitizeHttpUrl(String url) {
        String cleaned = sanitizeNullable(url);
        if (cleaned == null) {
            return null;
        }
        String lower = cleaned.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return cleaned;
        }
        if (!lower.contains("://") && !lower.startsWith("javascript:") && !lower.startsWith("data:")) {
            return "https://" + cleaned;
        }
        return null;
    }

    public static String sanitizeCsvCell(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replace("\r", " ").replace("\n", " ");
        if (!cleaned.isEmpty()) {
            char first = cleaned.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                cleaned = "'" + cleaned;
            }
        }
        return cleaned;
    }
}
