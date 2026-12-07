package com.campussphere.repository;

import com.campussphere.entity.EventRegistration;
import com.campussphere.enums.AttendanceStatus;
import com.campussphere.enums.RegistrationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EventRegistrationRepository extends JpaRepository<EventRegistration, Long> {

    Optional<EventRegistration> findByEventIdAndStudentId(Long eventId, Long studentId);

    Optional<EventRegistration> findByEventIdAndStudentIdAndStatus(Long eventId, Long studentId, RegistrationStatus status);

    boolean existsByEventIdAndStudentIdAndStatus(Long eventId, Long studentId, RegistrationStatus status);

    long countByEventIdAndStatus(Long eventId, RegistrationStatus status);

    long countByEventId(Long eventId);

    long countByStatus(RegistrationStatus status);

    long countByEventClubIdAndStatus(Long clubId, RegistrationStatus status);

    long countByStudentIdAndStatus(Long studentId, RegistrationStatus status);

    @Query("""
        SELECT r FROM EventRegistration r
        JOIN FETCH r.event e
        JOIN FETCH e.club c
        LEFT JOIN FETCH r.attendance a
        WHERE r.student.id = :studentId
        ORDER BY r.registeredAt DESC
        """)
    List<EventRegistration> findAllByStudentIdWithDetails(@Param("studentId") Long studentId);

    @Query("""
        SELECT r FROM EventRegistration r
        JOIN FETCH r.student s
        LEFT JOIN FETCH s.studentProfile sp
        LEFT JOIN FETCH r.attendance a
        WHERE r.event.id = :eventId
        AND (:status IS NULL OR r.status = :status)
        AND (:dept IS NULL OR :dept = '' OR LOWER(sp.department) = LOWER(:dept))
        AND (:year IS NULL OR sp.academicYear = :year)
        AND (:attendanceStatus IS NULL OR COALESCE(a.status, com.campussphere.enums.AttendanceStatus.NOT_MARKED) = :attendanceStatus)
        AND (:search IS NULL OR :search = '' OR
             LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(s.email) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(sp.studentId) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(r.registrationReference) LIKE LOWER(CONCAT('%', :search, '%')))
        """)
    Page<EventRegistration> searchEventParticipants(@Param("eventId") Long eventId,
                                                    @Param("search") String search,
                                                    @Param("dept") String department,
                                                    @Param("year") Integer academicYear,
                                                    @Param("status") RegistrationStatus status,
                                                    @Param("attendanceStatus") AttendanceStatus attendanceStatus,
                                                    Pageable pageable);

    @Query("""
        SELECT r FROM EventRegistration r
        JOIN FETCH r.student s
        LEFT JOIN FETCH s.studentProfile sp
        LEFT JOIN FETCH r.attendance a
        WHERE r.event.id = :eventId
        AND (:status IS NULL OR r.status = :status)
        AND (:dept IS NULL OR :dept = '' OR LOWER(sp.department) = LOWER(:dept))
        AND (:year IS NULL OR sp.academicYear = :year)
        AND (:attendanceStatus IS NULL OR COALESCE(a.status, com.campussphere.enums.AttendanceStatus.NOT_MARKED) = :attendanceStatus)
        AND (:search IS NULL OR :search = '' OR
             LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(s.email) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(sp.studentId) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(r.registrationReference) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY r.registeredAt DESC
        """)
    List<EventRegistration> findAllEventParticipantsFiltered(@Param("eventId") Long eventId,
                                                             @Param("search") String search,
                                                             @Param("dept") String department,
                                                             @Param("year") Integer academicYear,
                                                             @Param("status") RegistrationStatus status,
                                                             @Param("attendanceStatus") AttendanceStatus attendanceStatus);

    @Query("""
        SELECT r FROM EventRegistration r
        JOIN FETCH r.event e
        JOIN FETCH e.club c
        JOIN FETCH r.student s
        LEFT JOIN FETCH s.studentProfile sp
        LEFT JOIN FETCH r.attendance a
        WHERE r.id = :regId
        """)
    Optional<EventRegistration> findByIdWithFullDetails(@Param("regId") Long regId);

    @Query("""
        SELECT r FROM EventRegistration r
        JOIN FETCH r.event e
        JOIN FETCH e.club c
        JOIN FETCH r.student s
        LEFT JOIN FETCH s.studentProfile sp
        LEFT JOIN FETCH r.attendance a
        ORDER BY r.registeredAt DESC
        """)
    Page<EventRegistration> findAllWithDetails(Pageable pageable);

    @Query("""
        SELECT r FROM EventRegistration r
        JOIN FETCH r.student s
        WHERE r.event.id = :eventId AND r.status = com.campussphere.enums.RegistrationStatus.CONFIRMED
        """)
    List<EventRegistration> findConfirmedWithStudentByEventId(@Param("eventId") Long eventId);
}
