package com.campussphere.service.impl;

import com.campussphere.dto.ClubReportDto;
import com.campussphere.dto.EventReportDto;
import com.campussphere.dto.ParticipantDto;
import com.campussphere.dto.PlatformReportDto;
import com.campussphere.entity.Club;
import com.campussphere.entity.Event;
import com.campussphere.entity.EventRegistration;
import com.campussphere.entity.User;
import com.campussphere.enums.*;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.mapper.ParticipantMapper;
import com.campussphere.repository.*;
import com.campussphere.service.ClubService;
import com.campussphere.service.ReportService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ReportServiceImpl implements ReportService {

    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final ClubRepository clubRepository;
    private final UserRepository userRepository;
    private final ClubService clubService;
    private final ParticipantMapper participantMapper;

    public ReportServiceImpl(EventRepository eventRepository,
                             EventRegistrationRepository registrationRepository,
                             ClubRepository clubRepository,
                             UserRepository userRepository,
                             ClubService clubService,
                             ParticipantMapper participantMapper) {
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.clubRepository = clubRepository;
        this.userRepository = userRepository;
        this.clubService = clubService;
        this.participantMapper = participantMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public EventReportDto generateEventReport(User actor, Long eventId, ReportStage stage) {
        Event event = eventRepository.findByIdWithClub(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found."));
        authorizeEventAccess(actor, event);

        ReportStage effectiveStage = stage != null ? stage : inferStage(event.getStatus());

        List<EventRegistration> regs = registrationRepository.findAllEventParticipantsFiltered(
                eventId, null, null, null, null, null);
        List<ParticipantDto> participants = regs.stream().map(participantMapper::toDto).toList();

        long totalRegs = participants.size();
        long confirmedRegs = participants.stream()
                .filter(p -> p.registrationStatus() == RegistrationStatus.CONFIRMED).count();
        long cancelledRegs = participants.stream()
                .filter(p -> p.registrationStatus() == RegistrationStatus.CANCELLED).count();

        long presentCount = participants.stream()
                .filter(p -> p.registrationStatus() == RegistrationStatus.CONFIRMED && p.attendanceStatus() == AttendanceStatus.PRESENT).count();
        long absentCount = participants.stream()
                .filter(p -> p.registrationStatus() == RegistrationStatus.CONFIRMED && p.attendanceStatus() == AttendanceStatus.ABSENT).count();
        long notMarkedCount = participants.stream()
                .filter(p -> p.registrationStatus() == RegistrationStatus.CONFIRMED && p.attendanceStatus() == AttendanceStatus.NOT_MARKED).count();

        double attendancePct = confirmedRegs > 0 ? round2((presentCount * 100.0) / confirmedRegs) : 0.0;

        Map<String, Long> deptBreakdown = new TreeMap<>();
        Map<Integer, Long> yearBreakdown = new TreeMap<>();
        for (ParticipantDto p : participants) {
            if (p.registrationStatus() == RegistrationStatus.CONFIRMED) {
                String dept = p.department() != null ? p.department() : "Unknown";
                deptBreakdown.merge(dept, 1L, Long::sum);
                if (p.academicYear() != null) {
                    yearBreakdown.merge(p.academicYear(), 1L, Long::sum);
                }
            }
        }

        return new EventReportDto(
                event.getId(),
                event.getTitle(),
                event.getClub().getName(),
                event.getEventDate(),
                event.getVenue(),
                event.getStatus(),
                effectiveStage,
                event.getMaxCapacity(),
                totalRegs,
                confirmedRegs,
                cancelledRegs,
                event.getRemainingSeats(),
                presentCount,
                absentCount,
                notMarkedCount,
                attendancePct,
                deptBreakdown,
                yearBreakdown,
                participants
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ClubReportDto generateClubReport(User actor, Long clubId, LocalDate fromDate, LocalDate toDate) {
        Club club;
        if (actor.getRole() == UserRole.SUPER_ADMIN) {
            club = clubRepository.findById(clubId)
                    .orElseThrow(() -> new ResourceNotFoundException("Club not found."));
        } else if (actor.getRole() == UserRole.CLUB_COORDINATOR) {
            club = clubService.getClubForCoordinator(actor);
            if (clubId != null && !club.getId().equals(clubId)) {
                throw new UnauthorizedActionException("You can only generate reports for your own club.");
            }
        } else {
            throw new UnauthorizedActionException("Access denied.");
        }

        List<Event> events = eventRepository.findEventsForReport(club.getId(), null, fromDate, toDate);
        long totalEvents = events.size();
        long upcoming = events.stream().filter(e -> e.getStatus() == EventStatus.PUBLISHED
                || e.getStatus() == EventStatus.REGISTRATION_OPEN
                || e.getStatus() == EventStatus.REGISTRATION_CLOSED).count();
        long ongoing = events.stream().filter(e -> e.getStatus() == EventStatus.ONGOING).count();
        long completed = events.stream().filter(e -> e.getStatus() == EventStatus.COMPLETED).count();
        long cancelled = events.stream().filter(e -> e.getStatus() == EventStatus.CANCELLED).count();

        long totalRegs = 0;
        long confirmedRegs = 0;
        long presentCount = 0;

        for (Event e : events) {
            List<EventRegistration> regs = registrationRepository.findAllEventParticipantsFiltered(
                    e.getId(), null, null, null, null, null);
            totalRegs += regs.size();
            for (EventRegistration r : regs) {
                if (r.getStatus() == RegistrationStatus.CONFIRMED) {
                    confirmedRegs++;
                    if (r.getAttendance() != null && r.getAttendance().getStatus() == AttendanceStatus.PRESENT) {
                        presentCount++;
                    }
                }
            }
        }

        double attendancePct = confirmedRegs > 0 ? round2((presentCount * 100.0) / confirmedRegs) : 0.0;

        List<ClubReportDto.PopularEventStat> popular = events.stream()
                .sorted(Comparator.comparingInt(Event::getConfirmedCount).reversed())
                .limit(5)
                .map(e -> new ClubReportDto.PopularEventStat(e.getId(), e.getTitle(), e.getConfirmedCount(), e.getMaxCapacity()))
                .toList();

        return new ClubReportDto(
                club.getId(),
                club.getName(),
                club.getStatus(),
                totalEvents,
                upcoming,
                ongoing,
                completed,
                cancelled,
                totalRegs,
                confirmedRegs,
                presentCount,
                attendancePct,
                popular
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformReportDto generatePlatformReport(User superAdmin, LocalDate fromDate, LocalDate toDate) {
        if (superAdmin.getRole() != UserRole.SUPER_ADMIN) {
            throw new UnauthorizedActionException("Super Admin privileges are required.");
        }

        List<Club> allClubs = clubRepository.findAllByOrderByCreatedAtDesc();
        long activeClubs = allClubs.stream().filter(c -> c.getStatus() == ClubStatus.ACTIVE).count();
        long totalStudents = userRepository.countByRole(UserRole.STUDENT);

        List<Event> events = eventRepository.findEventsForReport(null, null, fromDate, toDate);
        long totalEvents = events.size();
        long publishedEvents = events.stream().filter(e -> e.getStatus().isPubliclyVisible()).count();

        Map<Long, List<Event>> eventsByClub = new HashMap<>();
        Map<String, Long> monthlyStats = new TreeMap<>();
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyy-MM");

        long totalConfirmed = 0;
        long totalPresent = 0;
        Map<String, Long> departmentBreakdown = new TreeMap<>();

        for (Event e : events) {
            eventsByClub.computeIfAbsent(e.getClub().getId(), k -> new ArrayList<>()).add(e);
            monthlyStats.merge(e.getEventDate().format(monthFmt), 1L, Long::sum);
        }

        List<PlatformReportDto.ClubComparisonStat> comparisons = new ArrayList<>();
        for (Club club : allClubs) {
            List<Event> clubEvents = eventsByClub.getOrDefault(club.getId(), List.of());
            long clubConfirmed = 0;
            long clubPresent = 0;
            for (Event e : clubEvents) {
                List<EventRegistration> regs = registrationRepository.findAllEventParticipantsFiltered(
                        e.getId(), null, null, null, RegistrationStatus.CONFIRMED, null);
                clubConfirmed += regs.size();
                for (EventRegistration r : regs) {
                    if (r.getAttendance() != null && r.getAttendance().getStatus() == AttendanceStatus.PRESENT) {
                        clubPresent++;
                    }
                    if (r.getStudent().getStudentProfile() != null) {
                        departmentBreakdown.merge(r.getStudent().getStudentProfile().getDepartment(), 1L, Long::sum);
                    }
                }
            }
            totalConfirmed += clubConfirmed;
            totalPresent += clubPresent;
            comparisons.add(new PlatformReportDto.ClubComparisonStat(
                    club.getId(), club.getName(), clubEvents.size(), clubConfirmed, clubPresent));
        }

        double overallAttendance = totalConfirmed > 0 ? round2((totalPresent * 100.0) / totalConfirmed) : 0.0;

        return new PlatformReportDto(
                activeClubs,
                allClubs.size(),
                totalStudents,
                totalEvents,
                publishedEvents,
                totalConfirmed,
                totalPresent,
                overallAttendance,
                comparisons,
                monthlyStats,
                departmentBreakdown
        );
    }

    private void authorizeEventAccess(User actor, Event event) {
        if (actor.getRole() == UserRole.SUPER_ADMIN) {
            return;
        }
        if (actor.getRole() == UserRole.CLUB_COORDINATOR) {
            Club club = clubService.getClubForCoordinator(actor);
            if (event.getClub().getId().equals(club.getId())) {
                return;
            }
        }
        throw new UnauthorizedActionException("You are not authorized to view reports for this event.");
    }

    private ReportStage inferStage(EventStatus status) {
        if (status == EventStatus.ONGOING) {
            return ReportStage.DURING;
        }
        if (status == EventStatus.COMPLETED) {
            return ReportStage.AFTER;
        }
        return ReportStage.BEFORE;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
