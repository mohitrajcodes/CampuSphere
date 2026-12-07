package com.campussphere.dto;

public record PlatformStatsDto(
        long activeClubs,
        long publishedEvents,
        long registeredStudents,
        long confirmedRegistrations
) {}
