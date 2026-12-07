package com.campussphere.enums;

public enum ClubStatus {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    private final String displayName;

    ClubStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
