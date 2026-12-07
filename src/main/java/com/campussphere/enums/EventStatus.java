package com.campussphere.enums;

import java.util.EnumSet;
import java.util.Set;

public enum EventStatus {
    DRAFT("Draft"),
    PUBLISHED("Published"),
    REGISTRATION_OPEN("Registration Open"),
    REGISTRATION_CLOSED("Registration Closed"),
    ONGOING("Ongoing"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String displayName;

    EventStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isPubliclyVisible() {
        return this != DRAFT;
    }

    public Set<EventStatus> allowedTransitions() {
        return switch (this) {
            case DRAFT -> EnumSet.of(DRAFT, PUBLISHED, REGISTRATION_OPEN, CANCELLED);
            case PUBLISHED -> EnumSet.of(PUBLISHED, DRAFT, REGISTRATION_OPEN, REGISTRATION_CLOSED, ONGOING, CANCELLED);
            case REGISTRATION_OPEN -> EnumSet.of(REGISTRATION_OPEN, REGISTRATION_CLOSED, ONGOING, CANCELLED);
            case REGISTRATION_CLOSED -> EnumSet.of(REGISTRATION_CLOSED, REGISTRATION_OPEN, ONGOING, COMPLETED, CANCELLED);
            case ONGOING -> EnumSet.of(ONGOING, COMPLETED, CANCELLED);
            case COMPLETED -> EnumSet.of(COMPLETED);
            case CANCELLED -> EnumSet.of(CANCELLED);
        };
    }

    public boolean canTransitionTo(EventStatus target) {
        return allowedTransitions().contains(target);
    }
}
