package com.campussphere.dto;

import com.campussphere.enums.AttendanceStatus;
import com.campussphere.enums.RegistrationStatus;

import java.time.LocalDateTime;

public record ParticipantDto(
        Long registrationId,
        String registrationReference,
        Long studentUserId,
        String studentName,
        String studentId,
        String email,
        String department,
        Integer academicYear,
        Integer semester,
        LocalDateTime registeredAt,
        RegistrationStatus registrationStatus,
        AttendanceStatus attendanceStatus,
        LocalDateTime markedAt,
        String markedByName,
        String remarks
) {}
