package com.campussphere.enums;

public enum EventType {
    INDIVIDUAL("Individual"),
    TEAM("Team"),
    OFFLINE("In-Person"),
    ONLINE("Online"),
    HYBRID("Hybrid");

    private final String displayName;

    EventType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
