package com.campussphere.service;

import com.campussphere.dto.ParticipantDto;
import com.campussphere.entity.User;
import com.campussphere.enums.AttendanceStatus;
import com.campussphere.enums.RegistrationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AttendanceService {

    Page<ParticipantDto> searchParticipants(User actor,
                                            Long eventId,
                                            String search,
                                            String department,
                                            Integer academicYear,
                                            RegistrationStatus registrationStatus,
                                            AttendanceStatus attendanceStatus,
                                            Pageable pageable);

    List<ParticipantDto> getAllParticipantsFiltered(User actor,
                                                    Long eventId,
                                                    String search,
                                                    String department,
                                                    Integer academicYear,
                                                    RegistrationStatus registrationStatus,
                                                    AttendanceStatus attendanceStatus);

    void markAttendance(User actor, Long registrationId, AttendanceStatus status, String remarks, String ipAddress);

    void bulkMarkAttendance(User actor, Long eventId, List<Long> registrationIds, AttendanceStatus status, String ipAddress);
}
