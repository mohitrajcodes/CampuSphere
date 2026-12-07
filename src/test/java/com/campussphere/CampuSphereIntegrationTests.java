package com.campussphere;

import com.campussphere.dto.ClubOnboardingDto;
import com.campussphere.dto.CoordinatorActivationDto;
import com.campussphere.dto.EventFormDto;
import com.campussphere.dto.StudentRegistrationDto;
import com.campussphere.entity.*;
import com.campussphere.enums.*;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.RegistrationConflictException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.reporting.ReportExportService;
import com.campussphere.repository.*;
import com.campussphere.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampuSphereIntegrationTests {

    @Autowired private MockMvc mockMvc;

    @Autowired private AuthService authService;
    @Autowired private ClubService clubService;
    @Autowired private EventService eventService;
    @Autowired private RegistrationService registrationService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private ReportService reportService;
    @Autowired private ReportExportService reportExportService;
    @Autowired private PlatformSettingService settingService;

    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private ClubRepository clubRepository;
    @Autowired private ClubOnboardingRequestRepository onboardingRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private EventRegistrationRepository registrationRepository;
    @Autowired private AttendanceRepository attendanceRepository;

    private User superAdmin;

    @BeforeEach
    void setup() {
        attendanceRepository.deleteAll();
        registrationRepository.deleteAll();
        eventRepository.deleteAll();
        onboardingRepository.deleteAll();
        clubRepository.deleteAll();
        tokenRepository.deleteAll();
        userRepository.findAll().stream()
                .filter(u -> u.getRole() != UserRole.SUPER_ADMIN)
                .forEach(userRepository::delete);

        superAdmin = userRepository.findByRoleOrderByCreatedAtDesc(UserRole.SUPER_ADMIN)
                .stream().findFirst().orElseThrow();
        settingService.updateSetting("allowed_email_domains", "", superAdmin);
        settingService.updateSetting("student_email_verification_required", "true", superAdmin);
    }

    @Test
    void studentRegistrationEmailVerificationAndDuplicatePrevention() {
        StudentRegistrationDto dto = buildStudentDto("Ananya Sen", "ananya@bcet-test.edu", "BCET-2026-001");
        User registered = authService.registerStudent(dto, "127.0.0.1");

        assertThat(registered.getRole()).isEqualTo(UserRole.STUDENT);
        assertThat(registered.isEmailVerified()).isFalse();

        // Duplicate email fails
        StudentRegistrationDto dupEmail = buildStudentDto("Other", "ananya@bcet-test.edu", "BCET-2026-002");
        assertThatThrownBy(() -> authService.registerStudent(dupEmail, "127.0.0.1"))
                .isInstanceOf(BusinessValidationException.class);

        // Duplicate student ID fails
        StudentRegistrationDto dupId = buildStudentDto("Other", "other@bcet-test.edu", "BCET-2026-001");
        assertThatThrownBy(() -> authService.registerStudent(dupId, "127.0.0.1"))
                .isInstanceOf(BusinessValidationException.class);

        // Verify email via token
        EmailVerificationToken token = tokenRepository.findAll().stream()
                .filter(t -> t.getUser().getId().equals(registered.getId()) && t.getTokenType() == TokenType.EMAIL_VERIFICATION)
                .findFirst().orElseThrow();
        authService.verifyStudentEmail(token.getToken(), "127.0.0.1");

        User verified = userRepository.findById(registered.getId()).orElseThrow();
        assertThat(verified.isEmailVerified()).isTrue();

        // Reusing token fails
        assertThatThrownBy(() -> authService.verifyStudentEmail(token.getToken(), "127.0.0.1"))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void clubOnboardingApprovalRejectionAndCoordinatorIsolation() {
        // Submit onboarding request A
        ClubOnboardingRequest reqA = clubService.submitOnboardingRequest(
                buildClubOnboarding("Robotics Society", "robo@bcet-test.edu", "BCET-C-01"), null, "127.0.0.1");
        assertThat(reqA.getStatus()).isEqualTo(OnboardingStatus.PENDING);

        // Reject test on request B
        ClubOnboardingRequest reqB = clubService.submitOnboardingRequest(
                buildClubOnboarding("Drama Club", "drama@bcet-test.edu", "BCET-C-02"), null, "127.0.0.1");
        ClubOnboardingRequest rejected = clubService.rejectOnboardingRequest(reqB.getId(), "Incomplete details", superAdmin, "127.0.0.1");
        assertThat(rejected.getStatus()).isEqualTo(OnboardingStatus.REJECTED);

        // Approve request A -> coordinator is immediately active with onboarding password
        Club clubA = clubService.approveOnboardingRequest(reqA.getId(), "Approved", superAdmin, "127.0.0.1");
        assertThat(clubA.getStatus()).isEqualTo(ClubStatus.ACTIVE);
        User coordA = clubA.getCoordinator();
        assertThat(coordA.isEnabled()).isTrue();
        assertThat(coordA.isEmailVerified()).isTrue();

        // Onboard & approve second club B
        ClubOnboardingRequest reqC = clubService.submitOnboardingRequest(
                buildClubOnboarding("Coding Guild", "code@bcet-test.edu", "BCET-C-03"), null, "127.0.0.1");
        Club clubB = clubService.approveOnboardingRequest(reqC.getId(), "Approved", superAdmin, "127.0.0.1");
        User coordB = clubB.getCoordinator();

        // Coord A creates an event
        Event eventA = eventService.createEvent(coordA, buildEventForm("RoboWars 2026", 10, EventStatus.REGISTRATION_OPEN), null, "127.0.0.1");

        // IDOR check: Coord B CANNOT edit, cancel, or view participants of Club A's event
        final User finalCoordB = coordB;
        assertThatThrownBy(() -> eventService.getEventForCoordinator(finalCoordB, eventA.getId()))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThatThrownBy(() -> eventService.cancelEvent(finalCoordB, eventA.getId(), "Malicious", "127.0.0.1"))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThatThrownBy(() -> attendanceService.searchParticipants(finalCoordB, eventA.getId(), null, null, null, null, null, PageRequest.of(0, 10)))
                .isInstanceOf(UnauthorizedActionException.class);
    }

    @Test
    void eventLifecycleRegistrationAttendanceAndReportExports() {
        User coord = createActiveClubWithCoordinator("Tech Circle", "tech@bcet-test.edu");
        User student = createVerifiedStudent("Rohit Das", "rohit@bcet-test.edu", "BCET-2026-101");

        // Create DRAFT event -> not visible publicly
        Event draft = eventService.createEvent(coord, buildEventForm("AI Workshop", 2, EventStatus.DRAFT), null, "127.0.0.1");
        assertThatThrownBy(() -> eventService.getPublicEventById(draft.getId()))
                .isInstanceOf(RuntimeException.class);

        // Publish & open registration
        Event published = eventService.publishEvent(coord, draft.getId(), "127.0.0.1");
        assertThat(published.getStatus()).isEqualTo(EventStatus.REGISTRATION_OPEN);
        assertThat(eventService.getPublicEventById(published.getId()).getTitle()).isEqualTo("AI Workshop");

        // Student registers
        EventRegistration reg = registrationService.registerStudentForEvent(student, published.getId(), "Team Alpha", "127.0.0.1");
        assertThat(reg.getRegistrationReference()).startsWith("CS-");
        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);

        // Duplicate registration prevented
        assertThatThrownBy(() -> registrationService.registerStudentForEvent(student, published.getId(), null, "127.0.0.1"))
                .isInstanceOf(RegistrationConflictException.class);

        // Mark attendance PRESENT
        attendanceService.markAttendance(coord, reg.getId(), AttendanceStatus.PRESENT, "Attended full session", "127.0.0.1");

        // Reports & exports (PDF, Excel, CSV)
        var eventReport = reportService.generateEventReport(coord, published.getId(), ReportStage.AFTER);
        assertThat(eventReport.confirmedRegistrations()).isEqualTo(1);
        assertThat(eventReport.presentCount()).isEqualTo(1);
        assertThat(eventReport.attendancePercentage()).isEqualTo(100.0);

        byte[] pdf = reportExportService.exportEventReportPdf(eventReport);
        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");

        byte[] xlsx = reportExportService.exportEventReportExcel(eventReport);
        assertThat(xlsx.length).isGreaterThan(1000);
        assertThat(xlsx[0]).isEqualTo((byte) 'P');
        assertThat(xlsx[1]).isEqualTo((byte) 'K');

        byte[] csv = reportExportService.exportParticipantsCsv(eventReport.participants());
        assertThat(new String(csv)).contains(reg.getRegistrationReference());

        // Cancel registration -> frees seat
        EventRegistration cancelled = registrationService.cancelRegistration(student, reg.getId(), "Schedule conflict", "127.0.0.1");
        assertThat(cancelled.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(eventRepository.findById(published.getId()).orElseThrow().getConfirmedCount()).isEqualTo(0);

        // Cancelled event blocks registration
        eventService.cancelEvent(coord, published.getId(), "Speaker unavailable", "127.0.0.1");
        assertThatThrownBy(() -> registrationService.registerStudentForEvent(student, published.getId(), null, "127.0.0.1"))
                .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void concurrentRegistrationStrictlyEnforcesCapacity() throws Exception {
        User coord = createActiveClubWithCoordinator("Concurrency Club", "conc@bcet-test.edu");
        int capacity = 3;
        int totalStudents = 10;
        Event event = eventService.createEvent(coord, buildEventForm("Limited Seat Hackathon", capacity, EventStatus.REGISTRATION_OPEN), null, "127.0.0.1");

        List<User> students = new ArrayList<>();
        for (int i = 1; i <= totalStudents; i++) {
            students.add(createVerifiedStudent("Student " + i, "student" + i + "@bcet-test.edu", "BCET-CONC-" + i));
        }

        ExecutorService pool = Executors.newFixedThreadPool(totalStudents);
        CountDownLatch readyLatch = new CountDownLatch(totalStudents);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        List<Future<?>> futures = new ArrayList<>();
        for (User s : students) {
            futures.add(pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    registrationService.registerStudentForEvent(s, event.getId(), null, "127.0.0.1");
                    successCount.incrementAndGet();
                } catch (Exception ex) {
                    failureCount.incrementAndGet();
                }
            }));
        }

        readyLatch.await(10, TimeUnit.SECONDS);
        startLatch.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(successCount.get()).isEqualTo(capacity);
        assertThat(failureCount.get()).isEqualTo(totalStudents - capacity);
        assertThat(registrationRepository.countByEventIdAndStatus(event.getId(), RegistrationStatus.CONFIRMED)).isEqualTo(capacity);
        assertThat(eventRepository.findById(event.getId()).orElseThrow().getConfirmedCount()).isEqualTo(capacity);
    }

    @Test
    void openingRegistrationWithFutureOpenAtAllowsImmediateStudentRegistration() {
        User coord = createActiveClubWithCoordinator("GDGoC", "gdgoc@bcet-test.edu");
        User student = createVerifiedStudent("Priya Roy", "priya@bcet-test.edu", "BCET-2026-301");

        EventFormDto dto = buildEventForm("Event Test 2", 100, EventStatus.PUBLISHED);
        dto.setRegistrationOpenAt(LocalDateTime.now().plusDays(8));
        dto.setRegistrationDeadline(LocalDateTime.now().plusDays(9));

        Event published = eventService.createEvent(coord, dto, null, "127.0.0.1");
        assertThat(published.getStatus()).isEqualTo(EventStatus.PUBLISHED);
        assertThat(published.isRegistrationCurrentlyOpen()).isFalse();

        Event opened = eventService.reopenRegistration(coord, published.getId(), "127.0.0.1");
        assertThat(opened.getStatus()).isEqualTo(EventStatus.REGISTRATION_OPEN);
        assertThat(opened.isRegistrationCurrentlyOpen()).isTrue();
        assertThat(opened.getRegistrationOpenAt()).isBeforeOrEqualTo(LocalDateTime.now());

        EventRegistration reg = registrationService.registerStudentForEvent(student, opened.getId(), null, "127.0.0.1");
        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    void coordinatorAndStudentMvcPagesRenderCleanly() throws Exception {
        // Submit onboarding with password & approve -> coordinator can log in immediately
        ClubOnboardingRequest req = clubService.submitOnboardingRequest(
                buildClubOnboarding("Design Forum", "design@bcet-test.edu", "BCET-D-01"), null, "127.0.0.1");
        Club club = clubService.approveOnboardingRequest(req.getId(), "OK", superAdmin, "127.0.0.1");
        User coord = club.getCoordinator();

        Event event = eventService.createEvent(coord, buildEventForm("UX Sprint", 25, EventStatus.REGISTRATION_OPEN), null, "127.0.0.1");
        User student = createVerifiedStudent("Kabir Roy", "kabir@bcet-test.edu", "BCET-2026-205");
        EventRegistration reg = registrationService.registerStudentForEvent(student, event.getId(), null, "127.0.0.1");

        // Verify admin-created club generates working activation link page (no LazyInitializationException)
        com.campussphere.dto.AdminClubCreateDto adminClubDto = new com.campussphere.dto.AdminClubCreateDto();
        adminClubDto.setName("Music Club");
        adminClubDto.setShortDescription("Official BCET Music Club");
        adminClubDto.setDescription("Student music community at Bengal College of Engineering and Technology.");
        adminClubDto.setChiefCoordinatorName("Music Chief");
        adminClubDto.setChiefCoordinatorEmail("music@bcet-test.edu");
        Club musicClub = clubService.createClubByAdmin(adminClubDto, null, superAdmin, "127.0.0.1");
        final Long musicCoordId = musicClub.getCoordinator().getId();
        EmailVerificationToken musicToken = tokenRepository.findAll().stream()
                .filter(t -> t.getUser().getId().equals(musicCoordId) && t.getTokenType() == TokenType.COORDINATOR_ACTIVATION)
                .findFirst().orElseThrow();
        mockMvc.perform(get("/auth/activate-coordinator").param("token", musicToken.getToken())).andExpect(status().isOk());

        MockHttpSession adminSession = (MockHttpSession) mockMvc.perform(formLogin("/auth/login")
                        .user("email", "superadmin@bcet-test.local")
                        .password("TestSuperAdmin#2026!"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getRequest().getSession();

        mockMvc.perform(get("/admin/onboarding").session(adminSession)).andExpect(status().isOk());
        mockMvc.perform(get("/admin/clubs").session(adminSession)).andExpect(status().isOk());

        // Coordinator MVC session using the password chosen during club onboarding
        MockHttpSession coordSession = (MockHttpSession) mockMvc.perform(formLogin("/auth/login")
                        .user("email", "design@bcet-test.edu")
                        .password("CoordPass#2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/coordinator/dashboard"))
                .andReturn().getRequest().getSession();

        mockMvc.perform(get("/coordinator/dashboard").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/club").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/events").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/events/new").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/events/" + event.getId() + "/edit").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/events/" + event.getId() + "/participants").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/reports").session(coordSession)).andExpect(status().isOk());
        mockMvc.perform(get("/coordinator/settings").session(coordSession)).andExpect(status().isOk());

        // Student MVC session
        MockHttpSession studentSession = (MockHttpSession) mockMvc.perform(formLogin("/auth/login")
                        .user("email", "kabir@bcet-test.edu")
                        .password("StudentPass#2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"))
                .andReturn().getRequest().getSession();

        mockMvc.perform(get("/student/dashboard").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/student/registrations").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/student/registrations/" + reg.getId()).session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/student/profile").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/notifications").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/events").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/clubs").session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/events/" + event.getId()).session(studentSession)).andExpect(status().isOk());
        mockMvc.perform(get("/clubs/" + club.getSlug()).session(studentSession)).andExpect(status().isOk());
    }

    private StudentRegistrationDto buildStudentDto(String name, String email, String studentId) {
        StudentRegistrationDto dto = new StudentRegistrationDto();
        dto.setFullName(name);
        dto.setEmail(email);
        dto.setStudentId(studentId);
        dto.setDepartment("CSE");
        dto.setAcademicYear(3);
        dto.setSemester(5);
        dto.setPassword("StudentPass#2026");
        dto.setConfirmPassword("StudentPass#2026");
        return dto;
    }

    private User createVerifiedStudent(String name, String email, String studentId) {
        settingService.updateSetting("student_email_verification_required", "false", superAdmin);
        return authService.registerStudent(buildStudentDto(name, email, studentId), "127.0.0.1");
    }

    private ClubOnboardingDto buildClubOnboarding(String clubName, String coordEmail, String studentId) {
        ClubOnboardingDto dto = new ClubOnboardingDto();
        dto.setClubName(clubName);
        dto.setShortDescription("Official BCET student organization for " + clubName);
        dto.setDescription("Comprehensive student-driven club at Bengal College of Engineering and Technology.");
        dto.setCoordinatorName("Chief " + clubName);
        dto.setCoordinatorEmail(coordEmail);
        dto.setCoordinatorStudentId(studentId);
        dto.setCoordinatorDepartment("CSE");
        dto.setCoordinatorPassword("CoordPass#2026");
        dto.setCoordinatorConfirmPassword("CoordPass#2026");
        return dto;
    }

    private User createActiveClubWithCoordinator(String clubName, String coordEmail) {
        ClubOnboardingRequest req = clubService.submitOnboardingRequest(
                buildClubOnboarding(clubName, coordEmail, "ID-" + clubName.hashCode()), null, "127.0.0.1");
        Club club = clubService.approveOnboardingRequest(req.getId(), "OK", superAdmin, "127.0.0.1");
        User coord = club.getCoordinator();
        coord.setEnabled(true);
        coord.setEmailVerified(true);
        return userRepository.save(coord);
    }

    private EventFormDto buildEventForm(String title, int capacity, EventStatus status) {
        EventFormDto dto = new EventFormDto();
        dto.setTitle(title);
        dto.setDescription("Detailed description for " + title + " held at Bengal College of Engineering and Technology.");
        dto.setCategory(EventCategory.TECHNICAL);
        dto.setEventType(EventType.OFFLINE);
        dto.setEventDate(LocalDate.now().plusDays(10));
        dto.setStartTime(LocalTime.of(10, 0));
        dto.setEndTime(LocalTime.of(16, 0));
        dto.setVenue("BCET Seminar Hall");
        dto.setRegistrationOpenAt(LocalDateTime.now().minusHours(2));
        dto.setRegistrationDeadline(LocalDateTime.now().plusDays(9));
        dto.setMaxCapacity(capacity);
        dto.setStatus(status);
        return dto;
    }
}
