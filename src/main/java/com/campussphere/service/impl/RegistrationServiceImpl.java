package com.campussphere.service.impl;

import com.campussphere.entity.Attendance;
import com.campussphere.entity.Event;
import com.campussphere.entity.EventRegistration;
import com.campussphere.entity.User;
import com.campussphere.enums.*;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.RegistrationConflictException;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.repository.AttendanceRepository;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.repository.EventRepository;
import com.campussphere.service.AuditService;
import com.campussphere.service.NotificationService;
import com.campussphere.service.PlatformSettingService;
import com.campussphere.service.RegistrationService;
import com.campussphere.util.InputSanitizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.UUID;

@Service
public class RegistrationServiceImpl implements RegistrationService {

    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final AttendanceRepository attendanceRepository;
    private final PlatformSettingService settingService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public RegistrationServiceImpl(EventRepository eventRepository,
                                   EventRegistrationRepository registrationRepository,
                                   AttendanceRepository attendanceRepository,
                                   PlatformSettingService settingService,
                                   NotificationService notificationService,
                                   AuditService auditService) {
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.attendanceRepository = attendanceRepository;
        this.settingService = settingService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EventRegistration registerStudentForEvent(User student, Long eventId, String notes, String ipAddress) {
        if (student == null || student.getRole() != UserRole.STUDENT) {
            throw new UnauthorizedActionException("Only registered BCET students can register for events.");
        }
        if (!student.isEnabled() || !student.isEmailVerified()) {
            throw new BusinessValidationException("Your student account must be active and verified before registering.");
        }

        // Pessimistic row lock on the Event ensures concurrent requests serialize safely
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));

        if (event.getClub().getStatus() != ClubStatus.ACTIVE) {
            throw new BusinessValidationException("Cannot register for an event belonging to an inactive club.");
        }
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new BusinessValidationException("This event has been cancelled and is not accepting registrations.");
        }
        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessValidationException("This event has already been completed.");
        }
        if (event.getStatus() == EventStatus.DRAFT || event.getStatus() == EventStatus.PUBLISHED) {
            throw new BusinessValidationException("Registrations have not opened for this event yet.");
        }
        if (event.getStatus() == EventStatus.REGISTRATION_CLOSED || event.getStatus() == EventStatus.ONGOING) {
            throw new BusinessValidationException("Registrations are closed for this event.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(event.getRegistrationOpenAt())) {
            throw new BusinessValidationException("Registration window has not opened yet.");
        }
        if (now.isAfter(event.getRegistrationDeadline())) {
            throw new BusinessValidationException("The registration deadline for this event has passed.");
        }

        EventRegistration existing = registrationRepository.findByEventIdAndStudentId(eventId, student.getId()).orElse(null);
        if (existing != null && existing.getStatus() == RegistrationStatus.CONFIRMED) {
            throw new RegistrationConflictException("You are already registered for this event (Ref: " + existing.getRegistrationReference() + ").");
        }

        long currentConfirmed = registrationRepository.countByEventIdAndStatus(eventId, RegistrationStatus.CONFIRMED);
        if (currentConfirmed >= event.getMaxCapacity() || event.getConfirmedCount() >= event.getMaxCapacity()) {
            throw new RegistrationConflictException("Event capacity is full. No remaining seats available.");
        }

        EventRegistration registration;
        if (existing != null && existing.getStatus() == RegistrationStatus.CANCELLED) {
            registration = existing;
            registration.setStatus(RegistrationStatus.CONFIRMED);
            registration.setRegisteredAt(now);
            registration.setCancelledAt(null);
            registration.setCancellationReason(null);
            registration.setNotes(InputSanitizer.sanitizeNullable(notes));
            registration = registrationRepository.save(registration);
        } else {
            registration = new EventRegistration();
            registration.setEvent(event);
            registration.setStudent(student);
            registration.setStatus(RegistrationStatus.CONFIRMED);
            registration.setNotes(InputSanitizer.sanitizeNullable(notes));
            registration.setRegisteredAt(now);
            registration.setRegistrationReference("TMP-" + UUID.randomUUID());
            registration = registrationRepository.saveAndFlush(registration);

            String prefix = settingService.getSetting("registration_reference_prefix", "CS");
            String reference = String.format("%s-%d-EVT-%06d", prefix, Year.now().getValue(), registration.getId());
            registration.setRegistrationReference(reference);
            registration = registrationRepository.save(registration);
        }

        Attendance attendance = attendanceRepository.findByRegistrationId(registration.getId()).orElseGet(Attendance::new);
        attendance.setRegistration(registration);
        attendance.setStatus(AttendanceStatus.NOT_MARKED);
        attendance.setMarkedBy(null);
        attendance.setMarkedAt(null);
        attendance.setRemarks(null);
        attendanceRepository.save(attendance);

        event.setConfirmedCount((int) currentConfirmed + 1);
        eventRepository.save(event);

        notificationService.notifyUser(
                student,
                "Registration Confirmed: " + event.getTitle(),
                "Your seat is confirmed for '" + event.getTitle() + "' on " + event.getEventDate()
                        + " at " + event.getVenue() + ". Reference ID: " + registration.getRegistrationReference(),
                NotificationType.REGISTRATION,
                "/student/registrations/" + registration.getId(),
                true
        );

        auditService.log(student, "EVENT_REGISTERED", "EventRegistration", registration.getId().toString(),
                "Student registered for event '" + event.getTitle() + "' (Ref: " + registration.getRegistrationReference() + ")", ipAddress);
        return registration;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EventRegistration cancelRegistration(User student, Long registrationId, String reason, String ipAddress) {
        if (!settingService.getBooleanSetting("allow_registration_cancellation", true)) {
            throw new BusinessValidationException("Registration cancellations are currently disabled by platform policy.");
        }

        EventRegistration registration = registrationRepository.findByIdWithFullDetails(registrationId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found."));

        if (!registration.getStudent().getId().equals(student.getId())) {
            throw new UnauthorizedActionException("You can only cancel your own registrations.");
        }
        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new BusinessValidationException("This registration has already been cancelled.");
        }

        Event event = eventRepository.findByIdForUpdate(registration.getEvent().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));

        if (event.getStatus() == EventStatus.ONGOING
                || event.getStatus() == EventStatus.COMPLETED
                || event.getStatus() == EventStatus.CANCELLED) {
            throw new BusinessValidationException("Registrations cannot be cancelled once the event is ongoing, completed, or cancelled.");
        }

        LocalDateTime eventStart = LocalDateTime.of(event.getEventDate(), event.getStartTime());
        if (!LocalDateTime.now().isBefore(eventStart)) {
            throw new BusinessValidationException("Registrations cannot be cancelled after the event has started.");
        }

        registration.setStatus(RegistrationStatus.CANCELLED);
        registration.setCancelledAt(LocalDateTime.now());
        String sanitizedReason = InputSanitizer.sanitizeNullable(reason);
        registration.setCancellationReason(sanitizedReason != null ? sanitizedReason : "Cancelled by student");
        registration = registrationRepository.save(registration);

        long currentConfirmed = registrationRepository.countByEventIdAndStatus(event.getId(), RegistrationStatus.CONFIRMED);
        event.setConfirmedCount((int) currentConfirmed);
        eventRepository.save(event);

        notificationService.notifyUser(
                student,
                "Registration Cancelled: " + event.getTitle(),
                "Your registration (" + registration.getRegistrationReference() + ") for '" + event.getTitle() + "' has been cancelled.",
                NotificationType.CANCELLATION,
                "/student/registrations",
                true
        );

        auditService.log(student, "REGISTRATION_CANCELLED", "EventRegistration", registration.getId().toString(),
                "Student cancelled registration " + registration.getRegistrationReference(), ipAddress);
        return registration;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventRegistration> getStudentRegistrations(Long studentId) {
        return registrationRepository.findAllByStudentIdWithDetails(studentId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isStudentRegisteredForEvent(Long eventId, Long studentId) {
        return registrationRepository.existsByEventIdAndStudentIdAndStatus(eventId, studentId, RegistrationStatus.CONFIRMED);
    }

    @Override
    @Transactional(readOnly = true)
    public EventRegistration getRegistrationForStudent(User student, Long registrationId) {
        EventRegistration registration = registrationRepository.findByIdWithFullDetails(registrationId)
                .orElseThrow(() -> new ResourceNotFoundException("Registration not found."));
        if (!registration.getStudent().getId().equals(student.getId())) {
            throw new UnauthorizedActionException("Access denied: you cannot view another student's registration.");
        }
        return registration;
    }
}
