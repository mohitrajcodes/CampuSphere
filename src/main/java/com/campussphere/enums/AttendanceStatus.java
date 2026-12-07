package com.campussphere.enums;

public enum AttendanceStatus {
    NOT_MARKED("Not Marked"),
    PRESENT("Present"),
    ABSENT("Absent");

    private final String displayName;

    AttendanceStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
