package com.campussphere.mapper;

import com.campussphere.dto.ParticipantDto;
import com.campussphere.entity.Attendance;
import com.campussphere.entity.EventRegistration;
import com.campussphere.entity.StudentProfile;
import com.campussphere.entity.User;
import com.campussphere.enums.AttendanceStatus;
import org.springframework.stereotype.Component;

@Component
public class ParticipantMapper {

    public ParticipantDto toDto(EventRegistration registration) {
        User student = registration.getStudent();
        StudentProfile profile = student.getStudentProfile();
        Attendance attendance = registration.getAttendance();

        return new ParticipantDto(
                registration.getId(),
                registration.getRegistrationReference(),
                student.getId(),
                student.getFullName(),
                profile != null ? profile.getStudentId() : "N/A",
                student.getEmail(),
                profile != null ? profile.getDepartment() : "N/A",
                profile != null ? profile.getAcademicYear() : null,
                profile != null ? profile.getSemester() : null,
                registration.getRegisteredAt(),
                registration.getStatus(),
                attendance != null ? attendance.getStatus() : AttendanceStatus.NOT_MARKED,
                attendance != null ? attendance.getMarkedAt() : null,
                (attendance != null && attendance.getMarkedBy() != null) ? attendance.getMarkedBy().getFullName() : null,
                attendance != null ? attendance.getRemarks() : null
        );
    }
}
