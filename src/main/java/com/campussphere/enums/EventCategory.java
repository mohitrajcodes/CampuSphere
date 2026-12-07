package com.campussphere.enums;

public enum EventCategory {
    TECHNICAL("Technical"),
    CULTURAL("Cultural"),
    SPORTS("Sports"),
    WORKSHOP("Workshop"),
    SEMINAR("Seminar"),
    OTHER("Other");

    private final String displayName;

    EventCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
