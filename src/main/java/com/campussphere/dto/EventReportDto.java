package com.campussphere.dto;

import com.campussphere.enums.EventStatus;
import com.campussphere.enums.ReportStage;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record EventReportDto(
        Long eventId,
        String eventTitle,
        String clubName,
        LocalDate eventDate,
        String venue,
        EventStatus status,
        ReportStage stage,
        int maxCapacity,
        long totalRegistrations,
        long confirmedRegistrations,
        long cancelledRegistrations,
        int availableCapacity,
        long presentCount,
        long absentCount,
        long notMarkedCount,
        double attendancePercentage,
        Map<String, Long> departmentBreakdown,
        Map<Integer, Long> academicYearBreakdown,
        List<ParticipantDto> participants
) {}
