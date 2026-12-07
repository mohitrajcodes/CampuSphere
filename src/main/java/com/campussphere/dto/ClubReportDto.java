package com.campussphere.dto;

import com.campussphere.enums.ClubStatus;

import java.util.List;

public record ClubReportDto(
        Long clubId,
        String clubName,
        ClubStatus status,
        long totalEvents,
        long upcomingEvents,
        long ongoingEvents,
        long completedEvents,
        long cancelledEvents,
        long totalRegistrations,
        long confirmedRegistrations,
        long totalPresent,
        double attendancePercentage,
        List<PopularEventStat> popularEvents
) {
    public record PopularEventStat(Long eventId, String title, long confirmedRegistrations, int maxCapacity) {}
}
