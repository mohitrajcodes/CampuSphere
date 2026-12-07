package com.campussphere.enums;

public enum ReportStage {
    BEFORE("Pre-Event (Before)"),
    DURING("Live (During)"),
    AFTER("Post-Event (After)");

    private final String displayName;

    ReportStage(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
