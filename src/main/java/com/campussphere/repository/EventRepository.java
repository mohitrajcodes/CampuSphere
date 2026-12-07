package com.campussphere.repository;

import com.campussphere.entity.Event;
import com.campussphere.enums.EventCategory;
import com.campussphere.enums.EventStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT e FROM Event e JOIN FETCH e.club WHERE e.id = :id")
    Optional<Event> findByIdWithClub(@Param("id") Long id);

    @Query("SELECT e FROM Event e JOIN FETCH e.club WHERE e.slug = :slug")
    Optional<Event> findBySlugWithClub(@Param("slug") String slug);

    boolean existsBySlug(String slug);

    @Query("SELECT e FROM Event e JOIN FETCH e.club WHERE e.club.id = :clubId ORDER BY e.eventDate DESC, e.startTime DESC")
    List<Event> findByClubIdOrderByEventDateDescStartTimeDesc(@Param("clubId") Long clubId);

    @Query("SELECT e FROM Event e JOIN FETCH e.club WHERE e.club.id = :clubId AND e.status IN :statuses ORDER BY e.eventDate ASC, e.startTime ASC")
    List<Event> findByClubIdAndStatusInOrderByEventDateAscStartTimeAsc(@Param("clubId") Long clubId, @Param("statuses") Collection<EventStatus> statuses);

    long countByClubId(Long clubId);

    long countByClubIdAndStatus(Long clubId, EventStatus status);

    long countByClubIdAndStatusIn(Long clubId, Collection<EventStatus> statuses);

    long countByStatusIn(Collection<EventStatus> statuses);

    long countByStatus(EventStatus status);

    @Query("""
        SELECT e FROM Event e JOIN FETCH e.club c
        WHERE e.status <> com.campussphere.enums.EventStatus.DRAFT
        AND c.status = com.campussphere.enums.ClubStatus.ACTIVE
        AND (:category IS NULL OR e.category = :category)
        AND (:clubId IS NULL OR c.id = :clubId)
        AND (:status IS NULL OR e.status = :status)
        AND (:search IS NULL OR :search = '' OR
             LOWER(e.title) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(e.description) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(e.venue) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY e.eventDate ASC, e.startTime ASC
        """)
    Page<Event> searchPublicEvents(@Param("search") String search,
                                   @Param("category") EventCategory category,
                                   @Param("clubId") Long clubId,
                                   @Param("status") EventStatus status,
                                   Pageable pageable);

    @Query("""
        SELECT e FROM Event e JOIN FETCH e.club c
        WHERE e.status IN :statuses
        AND c.status = com.campussphere.enums.ClubStatus.ACTIVE
        ORDER BY e.featured DESC, e.eventDate ASC, e.startTime ASC
        """)
    List<Event> findUpcomingPublicEvents(@Param("statuses") Collection<EventStatus> statuses, Pageable pageable);

    @Query("""
        SELECT e FROM Event e JOIN FETCH e.club c
        WHERE (:clubId IS NULL OR c.id = :clubId)
        AND (:status IS NULL OR e.status = :status)
        AND (:fromDate IS NULL OR e.eventDate >= :fromDate)
        AND (:toDate IS NULL OR e.eventDate <= :toDate)
        ORDER BY e.eventDate DESC, e.startTime DESC
        """)
    List<Event> findEventsForReport(@Param("clubId") Long clubId,
                                    @Param("status") EventStatus status,
                                    @Param("fromDate") LocalDate fromDate,
                                    @Param("toDate") LocalDate toDate);

    @Query("""
        SELECT e FROM Event e
        WHERE e.status IN :statuses
        AND e.eventDate >= :fromDate
        """)
    List<Event> findActiveLifecycleCandidates(@Param("statuses") Collection<EventStatus> statuses,
                                              @Param("fromDate") LocalDate fromDate);

    @Query("""
        SELECT e FROM Event e JOIN FETCH e.club
        WHERE e.status IN :statuses
        AND e.reminderSent = false
        AND e.eventDate = :targetDate
        """)
    List<Event> findEventsNeedingReminder(@Param("statuses") Collection<EventStatus> statuses,
                                          @Param("targetDate") LocalDate targetDate);

    @Query("SELECT COALESCE(SUM(e.confirmedCount), 0) FROM Event e WHERE e.club.id = :clubId")
    long sumConfirmedByClubId(@Param("clubId") Long clubId);

    @Query("SELECT COALESCE(SUM(e.confirmedCount), 0) FROM Event e")
    long sumAllConfirmed();

    List<Event> findTop5ByClubIdOrderByConfirmedCountDesc(Long clubId);

    @Query("""
        SELECT e FROM Event e JOIN FETCH e.club c
        WHERE e.status = com.campussphere.enums.EventStatus.PUBLISHED
        AND e.registrationOpenAt <= :now
        AND e.registrationDeadline > :now
        """)
    List<Event> findPublishedReadyToOpen(@Param("now") LocalDateTime now);
}
