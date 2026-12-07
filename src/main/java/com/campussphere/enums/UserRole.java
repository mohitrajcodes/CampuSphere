package com.campussphere.enums;

public enum UserRole {
    SUPER_ADMIN("Super Admin"),
    CLUB_COORDINATOR("Club Coordinator"),
    STUDENT("Student");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
