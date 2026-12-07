package com.campussphere.service;

import com.campussphere.dto.EventFormDto;
import com.campussphere.entity.Event;
import com.campussphere.entity.User;
import com.campussphere.enums.EventCategory;
import com.campussphere.enums.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface EventService {

    Event createEvent(User coordinator, EventFormDto dto, MultipartFile posterFile, String ipAddress);

    Event updateEvent(User coordinator, Long eventId, EventFormDto dto, MultipartFile posterFile, String ipAddress);

    Event publishEvent(User coordinator, Long eventId, String ipAddress);

    Event closeRegistration(User coordinator, Long eventId, String ipAddress);

    Event reopenRegistration(User coordinator, Long eventId, String ipAddress);

    Event cancelEvent(User actor, Long eventId, String reason, String ipAddress);

    Event getPublicEventById(Long eventId);

    Event getPublicEventBySlug(String slug);

    Event getEventForCoordinator(User coordinator, Long eventId);

    Event getEventById(Long eventId);

    List<Event> getEventsForCoordinator(User coordinator);

    List<Event> getAllEventsForAdmin();

    List<Event> getPublicEventsByClub(Long clubId);

    List<Event> getUpcomingFeaturedEvents(int limit);

    Page<Event> searchPublicEvents(String search, EventCategory category, Long clubId, EventStatus status, Pageable pageable);

    EventFormDto toFormDto(Event event);
}
