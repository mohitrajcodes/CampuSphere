package com.campussphere.service.impl;

import com.campussphere.dto.EventFormDto;
import com.campussphere.entity.Club;
import com.campussphere.entity.Event;
import com.campussphere.entity.EventRegistration;
import com.campussphere.entity.User;
import com.campussphere.enums.*;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.repository.EventRepository;
import com.campussphere.service.*;
import com.campussphere.util.InputSanitizer;
import com.campussphere.util.SlugUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final ClubService clubService;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public EventServiceImpl(EventRepository eventRepository,
                            EventRegistrationRepository registrationRepository,
                            ClubService clubService,
                            FileStorageService fileStorageService,
                            NotificationService notificationService,
                            AuditService auditService) {
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.clubService = clubService;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public Event createEvent(User coordinator, EventFormDto dto, MultipartFile posterFile, String ipAddress) {
        Club club = clubService.getClubForCoordinator(coordinator);
        if (club.getStatus() != ClubStatus.ACTIVE) {
            throw new BusinessValidationException("Your club is currently inactive and cannot create events.");
        }

        validateEventSchedule(dto);

        EventStatus initialStatus = dto.getStatus() != null ? dto.getStatus() : EventStatus.DRAFT;
        if (initialStatus != EventStatus.DRAFT
                && initialStatus != EventStatus.PUBLISHED
                && initialStatus != EventStatus.REGISTRATION_OPEN) {
            throw new BusinessValidationException("Initial event status must be Draft, Published, or Registration Open.");
        }

        String posterPath = null;
        if (posterFile != null && !posterFile.isEmpty()) {
            posterPath = fileStorageService.storeImage(posterFile, "events");
        }

        Event event = new Event();
        event.setClub(club);
        event.setCreatedBy(coordinator);
        applyFormFields(event, dto);
        event.setSlug(generateUniqueEventSlug(dto.getTitle()));
        event.setPosterPath(posterPath);
        event.setStatus(resolveInitialEffectiveStatus(initialStatus, dto));
        syncScheduleForRegistrationOpen(event);
        event.setConfirmedCount(0);

        event = eventRepository.save(event);

        auditService.log(coordinator, "EVENT_CREATED", "Event", event.getId().toString(),
                "Created event '" + event.getTitle() + "' (" + event.getStatus() + ") for club " + club.getName(), ipAddress);
        return event;
    }

    @Override
    @Transactional
    public Event updateEvent(User coordinator, Long eventId, EventFormDto dto, MultipartFile posterFile, String ipAddress) {
        Event event = getEventForCoordinator(coordinator, eventId);
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessValidationException("Completed or cancelled events cannot be modified.");
        }

        validateEventSchedule(dto);

        if (dto.getMaxCapacity() < event.getConfirmedCount()) {
            throw new BusinessValidationException(
                    "Maximum capacity (" + dto.getMaxCapacity() + ") cannot be less than currently confirmed registrations ("
                            + event.getConfirmedCount() + ").");
        }

        EventStatus targetStatus = dto.getStatus() != null ? dto.getStatus() : event.getStatus();
        if (!event.getStatus().canTransitionTo(targetStatus)) {
            throw new BusinessValidationException(
                    "Invalid status transition from " + event.getStatus().getDisplayName() + " to " + targetStatus.getDisplayName() + ".");
        }

        boolean scheduleOrVenueChanged = !event.getEventDate().equals(dto.getEventDate())
                || !event.getStartTime().equals(dto.getStartTime())
                || !event.getVenue().equals(InputSanitizer.sanitizeText(dto.getVenue()));

        if (posterFile != null && !posterFile.isEmpty()) {
            String newPoster = fileStorageService.storeImage(posterFile, "events");
            fileStorageService.deleteIfExists(event.getPosterPath());
            event.setPosterPath(newPoster);
        }

        applyFormFields(event, dto);
        event.setStatus(targetStatus);
        syncScheduleForRegistrationOpen(event);
        event = eventRepository.save(event);

        if (scheduleOrVenueChanged && event.getStatus().isPubliclyVisible()) {
            notifyConfirmedParticipants(event,
                    "Event Schedule/Venue Updated: " + event.getTitle(),
                    "Details for '" + event.getTitle() + "' have been updated. New schedule: "
                            + event.getEventDate() + " at " + event.getStartTime() + ", Venue: " + event.getVenue() + ".",
                    NotificationType.EVENT_UPDATE);
        }

        auditService.log(coordinator, "EVENT_UPDATED", "Event", event.getId().toString(),
                "Updated event '" + event.getTitle() + "'", ipAddress);
        return event;
    }

    @Override
    @Transactional
    public Event publishEvent(User coordinator, Long eventId, String ipAddress) {
        Event event = getEventForCoordinator(coordinator, eventId);
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessValidationException("Cannot publish a completed or cancelled event.");
        }
        LocalDateTime now = LocalDateTime.now();
        EventStatus nextStatus = (!now.isBefore(event.getRegistrationOpenAt()) && now.isBefore(event.getRegistrationDeadline()))
                ? EventStatus.REGISTRATION_OPEN
                : EventStatus.PUBLISHED;
        event.setStatus(nextStatus);
        event = eventRepository.save(event);

        auditService.log(coordinator, "EVENT_PUBLISHED", "Event", event.getId().toString(),
                "Published event '" + event.getTitle() + "' with status " + nextStatus, ipAddress);
        return event;
    }

    @Override
    @Transactional
    public Event closeRegistration(User coordinator, Long eventId, String ipAddress) {
        Event event = getEventForCoordinator(coordinator, eventId);
        if (!event.getStatus().canTransitionTo(EventStatus.REGISTRATION_CLOSED)) {
            throw new BusinessValidationException("Cannot close registration from status " + event.getStatus().getDisplayName());
        }
        event.setStatus(EventStatus.REGISTRATION_CLOSED);
        event = eventRepository.save(event);

        auditService.log(coordinator, "EVENT_REGISTRATION_CLOSED", "Event", event.getId().toString(),
                "Closed registration for '" + event.getTitle() + "'", ipAddress);
        return event;
    }

    @Override
    @Transactional
    public Event reopenRegistration(User coordinator, Long eventId, String ipAddress) {
        Event event = getEventForCoordinator(coordinator, eventId);
        if (!event.getStatus().canTransitionTo(EventStatus.REGISTRATION_OPEN)) {
            throw new BusinessValidationException("Cannot open registration from status " + event.getStatus().getDisplayName());
        }
        event.setStatus(EventStatus.REGISTRATION_OPEN);
        syncScheduleForRegistrationOpen(event);
        event = eventRepository.save(event);

        auditService.log(coordinator, "EVENT_REGISTRATION_REOPENED", "Event", event.getId().toString(),
                "Opened registration for '" + event.getTitle() + "'", ipAddress);
        return event;
    }

    @Override
    @Transactional
    public Event cancelEvent(User actor, Long eventId, String reason, String ipAddress) {
        Event event = eventRepository.findByIdWithClub(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));

        if (actor.getRole() != UserRole.SUPER_ADMIN) {
            Club coordinatorClub = clubService.getClubForCoordinator(actor);
            if (!event.getClub().getId().equals(coordinatorClub.getId())) {
                throw new UnauthorizedActionException("You are not authorized to cancel another club's event.");
            }
        }

        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new BusinessValidationException("Completed events cannot be cancelled.");
        }
        if (event.getStatus() == EventStatus.CANCELLED) {
            return event;
        }

        String sanitizedReason = InputSanitizer.sanitizeNullable(reason);
        event.setStatus(EventStatus.CANCELLED);
        event.setCancellationReason(sanitizedReason != null ? sanitizedReason : "Cancelled by organizer");
        event = eventRepository.save(event);

        notifyConfirmedParticipants(event,
                "Event Cancelled: " + event.getTitle(),
                "We regret to inform you that '" + event.getTitle() + "' scheduled on " + event.getEventDate()
                        + " has been cancelled. Reason: " + event.getCancellationReason(),
                NotificationType.CANCELLATION);

        auditService.log(actor, "EVENT_CANCELLED", "Event", event.getId().toString(),
                "Cancelled event '" + event.getTitle() + "'. Reason: " + event.getCancellationReason(), ipAddress);
        return event;
    }

    @Override
    @Transactional(readOnly = true)
    public Event getPublicEventById(Long eventId) {
        Event event = eventRepository.findByIdWithClub(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
        if (event.getStatus() == EventStatus.DRAFT || event.getClub().getStatus() != ClubStatus.ACTIVE) {
            throw new ResourceNotFoundException("Event not found.");
        }
        return event;
    }

    @Override
    @Transactional(readOnly = true)
    public Event getPublicEventBySlug(String slug) {
        Event event = eventRepository.findBySlugWithClub(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
        if (event.getStatus() == EventStatus.DRAFT || event.getClub().getStatus() != ClubStatus.ACTIVE) {
            throw new ResourceNotFoundException("Event not found.");
        }
        return event;
    }

    @Override
    @Transactional(readOnly = true)
    public Event getEventForCoordinator(User coordinator, Long eventId) {
        Club club = clubService.getClubForCoordinator(coordinator);
        Event event = eventRepository.findByIdWithClub(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
        if (!event.getClub().getId().equals(club.getId())) {
            throw new UnauthorizedActionException("Access denied: this event belongs to another club.");
        }
        return event;
    }

    @Override
    @Transactional(readOnly = true)
    public Event getEventById(Long eventId) {
        return eventRepository.findByIdWithClub(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> getEventsForCoordinator(User coordinator) {
        Club club = clubService.getClubForCoordinator(coordinator);
        return eventRepository.findByClubIdOrderByEventDateDescStartTimeDesc(club.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> getAllEventsForAdmin() {
        return eventRepository.findEventsForReport(null, null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> getPublicEventsByClub(Long clubId) {
        return eventRepository.findByClubIdAndStatusInOrderByEventDateAscStartTimeAsc(
                clubId,
                EnumSet.of(EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED,
                        EventStatus.ONGOING, EventStatus.COMPLETED)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<Event> getUpcomingFeaturedEvents(int limit) {
        return eventRepository.findUpcomingPublicEvents(
                EnumSet.of(EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN, EventStatus.ONGOING),
                PageRequest.of(0, limit)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Event> searchPublicEvents(String search, EventCategory category, Long clubId, EventStatus status, Pageable pageable) {
        EventStatus effectiveStatus = (status == EventStatus.DRAFT) ? null : status;
        return eventRepository.searchPublicEvents(search, category, clubId, effectiveStatus, pageable);
    }

    @Override
    public EventFormDto toFormDto(Event event) {
        EventFormDto dto = new EventFormDto();
        dto.setId(event.getId());
        dto.setTitle(event.getTitle());
        dto.setDescription(event.getDescription());
        dto.setCategory(event.getCategory());
        dto.setEventType(event.getEventType());
        dto.setEventDate(event.getEventDate());
        dto.setStartTime(event.getStartTime());
        dto.setEndTime(event.getEndTime());
        dto.setVenue(event.getVenue());
        dto.setRegistrationOpenAt(event.getRegistrationOpenAt());
        dto.setRegistrationDeadline(event.getRegistrationDeadline());
        dto.setMaxCapacity(event.getMaxCapacity());
        dto.setParticipationInstructions(event.getParticipationInstructions());
        dto.setContactInfo(event.getContactInfo());
        dto.setStatus(event.getStatus());
        dto.setFeatured(event.isFeatured());
        return dto;
    }

    private void validateEventSchedule(EventFormDto dto) {
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BusinessValidationException("Event end time must be after start time.");
        }
        if (!dto.getRegistrationDeadline().isAfter(dto.getRegistrationOpenAt())) {
            throw new BusinessValidationException("Registration deadline must be after registration opening time.");
        }
        LocalDateTime eventEndDateTime = LocalDateTime.of(dto.getEventDate(), dto.getEndTime());
        if (dto.getRegistrationDeadline().isAfter(eventEndDateTime)) {
            throw new BusinessValidationException("Registration deadline cannot be after the event ends.");
        }
    }

    private void applyFormFields(Event event, EventFormDto dto) {
        event.setTitle(InputSanitizer.sanitizeText(dto.getTitle()));
        event.setDescription(InputSanitizer.sanitizeText(dto.getDescription()));
        event.setCategory(dto.getCategory());
        event.setEventType(dto.getEventType());
        event.setEventDate(dto.getEventDate());
        event.setStartTime(dto.getStartTime());
        event.setEndTime(dto.getEndTime());
        event.setVenue(InputSanitizer.sanitizeText(dto.getVenue()));
        event.setRegistrationOpenAt(dto.getRegistrationOpenAt());
        event.setRegistrationDeadline(dto.getRegistrationDeadline());
        event.setMaxCapacity(dto.getMaxCapacity());
        event.setParticipationInstructions(InputSanitizer.sanitizeNullable(dto.getParticipationInstructions()));
        event.setContactInfo(InputSanitizer.sanitizeNullable(dto.getContactInfo()));
        event.setFeatured(dto.isFeatured());
    }

    private void syncScheduleForRegistrationOpen(Event event) {
        if (event.getStatus() != EventStatus.REGISTRATION_OPEN) {
            return;
        }
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        if (now.isAfter(event.getRegistrationDeadline())) {
            throw new BusinessValidationException("Cannot open registration because the registration deadline has already passed. Update the deadline first.");
        }
        if (event.getRegistrationOpenAt() == null || now.isBefore(event.getRegistrationOpenAt())) {
            event.setRegistrationOpenAt(now);
        }
    }

    private EventStatus resolveInitialEffectiveStatus(EventStatus requested, EventFormDto dto) {
        if (requested == EventStatus.PUBLISHED) {
            LocalDateTime now = LocalDateTime.now();
            if (!now.isBefore(dto.getRegistrationOpenAt()) && now.isBefore(dto.getRegistrationDeadline())) {
                return EventStatus.REGISTRATION_OPEN;
            }
        }
        return requested;
    }

    private void notifyConfirmedParticipants(Event event, String title, String message, NotificationType type) {
        List<EventRegistration> confirmed = registrationRepository.findConfirmedWithStudentByEventId(event.getId());
        for (EventRegistration reg : confirmed) {
            notificationService.notifyUser(
                    reg.getStudent(),
                    title,
                    message,
                    type,
                    "/events/" + event.getId(),
                    true
            );
        }
    }

    private String generateUniqueEventSlug(String title) {
        String base = SlugUtil.toSlug(title);
        String candidate = base;
        int suffix = 2;
        while (eventRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }
}
