package com.campussphere.enums;

public enum NotificationType {
    REGISTRATION("Registration"),
    CANCELLATION("Cancellation"),
    EVENT_UPDATE("Event Update"),
    EVENT_REMINDER("Event Reminder"),
    CLUB_APPROVAL("Club Onboarding"),
    ACCOUNT("Account"),
    SYSTEM("System");

    private final String displayName;

    NotificationType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
