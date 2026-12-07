package com.campussphere.repository;

import com.campussphere.entity.Attendance;
import com.campussphere.enums.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByRegistrationId(Long registrationId);

    long countByStatus(AttendanceStatus status);

    long countByRegistrationEventIdAndStatus(Long eventId, AttendanceStatus status);

    long countByRegistrationEventClubIdAndStatus(Long clubId, AttendanceStatus status);

    long countByRegistrationStudentIdAndStatus(Long studentId, AttendanceStatus status);
}
