package com.campussphere.scheduler;

import com.campussphere.entity.Event;
import com.campussphere.entity.EventRegistration;
import com.campussphere.enums.EventStatus;
import com.campussphere.enums.NotificationType;
import com.campussphere.repository.EventRegistrationRepository;
import com.campussphere.repository.EventRepository;
import com.campussphere.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

@Component
@ConditionalOnProperty(value = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class EventLifecycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(EventLifecycleScheduler.class);

    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final NotificationService notificationService;

    public EventLifecycleScheduler(EventRepository eventRepository,
                                   EventRegistrationRepository registrationRepository,
                                   NotificationService notificationService) {
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelay = 300_000)
    @Transactional
    public void syncEventLifecyclesAndSendReminders() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Open registrations for PUBLISHED events whose window has started
        for (Event event : eventRepository.findPublishedReadyToOpen(now)) {
            event.setStatus(EventStatus.REGISTRATION_OPEN);
            eventRepository.save(event);
            log.info("Auto-opened registration for event {}", event.getTitle());
        }

        // 2. Transition REGISTRATION_OPEN / REGISTRATION_CLOSED / ONGOING events based on timestamps
        List<Event> candidates = eventRepository.findActiveLifecycleCandidates(
                EnumSet.of(EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED, EventStatus.ONGOING),
                LocalDate.now().minusDays(7)
        );
        for (Event event : candidates) {
            LocalDateTime eventStart = LocalDateTime.of(event.getEventDate(), event.getStartTime());
            LocalDateTime eventEnd = LocalDateTime.of(event.getEventDate(), event.getEndTime());

            if (now.isAfter(eventEnd) && event.getStatus() != EventStatus.COMPLETED) {
                event.setStatus(EventStatus.COMPLETED);
                eventRepository.save(event);
            } else if (!now.isBefore(eventStart) && !now.isAfter(eventEnd) && event.getStatus() != EventStatus.ONGOING) {
                event.setStatus(EventStatus.ONGOING);
                eventRepository.save(event);
            } else if (event.getStatus() == EventStatus.REGISTRATION_OPEN && now.isAfter(event.getRegistrationDeadline())) {
                event.setStatus(EventStatus.REGISTRATION_CLOSED);
                eventRepository.save(event);
                if (event.getClub().getCoordinator() != null) {
                    notificationService.notifyUser(
                            event.getClub().getCoordinator(),
                            "Registration Closed: " + event.getTitle(),
                            "The registration deadline has passed for '" + event.getTitle() + "'. Total confirmed participants: " + event.getConfirmedCount(),
                            NotificationType.EVENT_UPDATE,
                            "/coordinator/events/" + event.getId() + "/participants",
                            true
                    );
                }
            }
        }

        // 3. Send 24-hour reminders for tomorrow's events
        List<Event> reminderEvents = eventRepository.findEventsNeedingReminder(
                EnumSet.of(EventStatus.PUBLISHED, EventStatus.REGISTRATION_OPEN, EventStatus.REGISTRATION_CLOSED),
                LocalDate.now().plusDays(1)
        );
        for (Event event : reminderEvents) {
            List<EventRegistration> confirmed = registrationRepository.findConfirmedWithStudentByEventId(event.getId());
            for (EventRegistration reg : confirmed) {
                notificationService.notifyUser(
                        reg.getStudent(),
                        "Reminder: " + event.getTitle() + " is tomorrow!",
                        "Don't forget! '" + event.getTitle() + "' by " + event.getClub().getName()
                                + " takes place tomorrow at " + event.getStartTime() + " (" + event.getVenue() + "). Ref: " + reg.getRegistrationReference(),
                        NotificationType.EVENT_REMINDER,
                        "/student/registrations/" + reg.getId(),
                        true
                );
            }
            event.setReminderSent(true);
            eventRepository.save(event);
        }
    }
}
