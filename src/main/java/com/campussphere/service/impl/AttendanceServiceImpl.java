package com.campussphere.service.impl;

import com.campussphere.dto.ParticipantDto;
import com.campussphere.entity.*;
import com.campussphere.enums.AttendanceStatus;
import com.campussphere.enums.RegistrationStatus;
import com.campussphere.enums.UserRole;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.mapper.ParticipantMapper;
import com.campussphere.repository.AttendanceRepository;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.repository.EventRepository;
import com.campussphere.service.AttendanceService;
import com.campussphere.service.AuditService;
import com.campussphere.service.ClubService;
import com.campussphere.util.InputSanitizer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final AttendanceRepository attendanceRepository;
    private final ClubService clubService;
    private final ParticipantMapper participantMapper;
    private final AuditService auditService;

    public AttendanceServiceImpl(EventRepository eventRepository,
                                 EventRegistrationRepository registrationRepository,
                                 AttendanceRepository attendanceRepository,
                                 ClubService clubService,
                                 ParticipantMapper participantMapper,
                                 AuditService auditService) {
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.attendanceRepository = attendanceRepository;
        this.clubService = clubService;
        this.participantMapper = participantMapper;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ParticipantDto> searchParticipants(User actor,
                                                   Long eventId,
                                                   String search,
                                                   String department,
                                                   Integer academicYear,
                                                   RegistrationStatus registrationStatus,
                                                   AttendanceStatus attendanceStatus,
                                                   Pageable pageable) {
        authorizeEventAccess(actor, eventId);
        return registrationRepository.searchEventParticipants(
                eventId, search, department, academicYear, registrationStatus, attendanceStatus, pageable
        ).map(participantMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParticipantDto> getAllParticipantsFiltered(User actor,
                                                           Long eventId,
                                                           String search,
                                                           String department,
                                                           Integer academicYear,
                                                           RegistrationStatus registrationStatus,
                                                           AttendanceStatus attendanceStatus) {
        authorizeEventAccess(actor, eventId);
        return registrationRepository.findAllEventParticipantsFiltered(
                eventId, search, department, academicYear, registrationStatus, attendanceStatus
        ).stream().map(participantMapper::toDto).toList();
    }

    @Override
    @Transactional
    public void markAttendance(User actor, Long registrationId, AttendanceStatus status, String remarks, String ipAddress) {
        EventRegistration registration = registrationRepository.findByIdWithFullDetails(registrationId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found."));

        authorizeEventAccess(actor, registration.getEvent().getId());

        if (registration.getStatus() != RegistrationStatus.CONFIRMED) {
            throw new BusinessValidationException("Attendance can only be marked for confirmed registrations.");
        }

        Attendance attendance = attendanceRepository.findByRegistrationId(registrationId)
                .orElseGet(() -> {
                    Attendance a = new Attendance();
                    a.setRegistration(registration);
                    return a;
                });

        attendance.setStatus(status);
        attendance.setMarkedBy(actor);
        attendance.setMarkedAt(LocalDateTime.now());
        attendance.setRemarks(InputSanitizer.sanitizeNullable(remarks));
        attendanceRepository.save(attendance);

        auditService.log(actor, "ATTENDANCE_MARKED", "Attendance", attendance.getId().toString(),
                "Marked " + registration.getRegistrationReference() + " as " + status, ipAddress);
    }

    @Override
    @Transactional
    public void bulkMarkAttendance(User actor, Long eventId, List<Long> registrationIds, AttendanceStatus status, String ipAddress) {
        authorizeEventAccess(actor, eventId);
        if (registrationIds == null || registrationIds.isEmpty()) {
            throw new BusinessValidationException("Select at least one participant to mark attendance.");
        }
        int updated = 0;
        for (Long regId : registrationIds) {
            EventRegistration reg = registrationRepository.findByIdWithFullDetails(regId).orElse(null);
            if (reg != null && reg.getEvent().getId().equals(eventId) && reg.getStatus() == RegistrationStatus.CONFIRMED) {
                Attendance attendance = attendanceRepository.findByRegistrationId(regId)
                        .orElseGet(() -> {
                            Attendance a = new Attendance();
                            a.setRegistration(reg);
                            return a;
                        });
                attendance.setStatus(status);
                attendance.setMarkedBy(actor);
                attendance.setMarkedAt(LocalDateTime.now());
                attendanceRepository.save(attendance);
                updated++;
            }
        }
        auditService.log(actor, "ATTENDANCE_BULK_MARKED", "Event", eventId.toString(),
                "Bulk marked " + updated + " participants as " + status, ipAddress);
    }

    private void authorizeEventAccess(User actor, Long eventId) {
        Event event = eventRepository.findByIdWithClub(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
        if (actor.getRole() == UserRole.SUPER_ADMIN) {
            return;
        }
        if (actor.getRole() == UserRole.CLUB_COORDINATOR) {
            Club club = clubService.getClubForCoordinator(actor);
            if (event.getClub().getId().equals(club.getId())) {
                return;
            }
        }
        throw new UnauthorizedActionException("You are not authorized to manage participants or attendance for this event.");
    }
}
