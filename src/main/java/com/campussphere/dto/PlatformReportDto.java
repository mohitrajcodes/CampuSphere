package com.campussphere.dto;

import java.util.List;
import java.util.Map;

public record PlatformReportDto(
        long totalActiveClubs,
        long totalClubs,
        long totalStudents,
        long totalEvents,
        long publishedEvents,
        long totalConfirmedRegistrations,
        long totalPresent,
        double overallAttendancePercentage,
        List<ClubComparisonStat> clubComparisons,
        Map<String, Long> monthlyEventStats,
        Map<String, Long> departmentBreakdown
) {
    public record ClubComparisonStat(Long clubId, String clubName, long eventCount, long confirmedRegistrations, long presentCount) {}
}
