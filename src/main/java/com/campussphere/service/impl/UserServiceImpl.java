package com.campussphere.service.impl;

import com.campussphere.dto.PlatformStatsDto;
import com.campussphere.dto.StudentProfileUpdateDto;
import com.campussphere.entity.StudentProfile;
import com.campussphere.entity.User;
import com.campussphere.enums.ClubStatus;
import com.campussphere.enums.EventStatus;
import com.campussphere.enums.RegistrationStatus;
import com.campussphere.enums.UserRole;
import com.campussphere.exception.BusinessValidationException;
import com.campussphere.exception.ResourceNotFoundException;
import com.campussphere.exception.UnauthorizedActionException;
import com.campussphere.repository.*;
import com.campussphere.service.AuditService;
import com.campussphere.service.UserService;
import com.campussphere.util.InputSanitizer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ClubRepository clubRepository;
    private final EventRepository eventRepository;
    private final EventRegistrationRepository registrationRepository;
    private final AuditService auditService;

    public UserServiceImpl(UserRepository userRepository,
                           StudentProfileRepository studentProfileRepository,
                           ClubRepository clubRepository,
                           EventRepository eventRepository,
                           EventRegistrationRepository registrationRepository,
                           AuditService auditService) {
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.clubRepository = clubRepository;
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public User getUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<User> searchStudents(String search, Pageable pageable) {
        return userRepository.searchStudents(UserRole.STUDENT, search, pageable);
    }

    @Override
    @Transactional
    public User updateStudentProfile(User student, StudentProfileUpdateDto dto, String ipAddress) {
        User managed = getUserById(student.getId());
        managed.setFullName(InputSanitizer.sanitizeText(dto.getFullName()));
        userRepository.save(managed);

        StudentProfile profile = studentProfileRepository.findByUserId(managed.getId())
                .orElseThrow(() -> new BusinessValidationException("Student profile record not found."));
        profile.setDepartment(InputSanitizer.sanitizeText(dto.getDepartment()));
        profile.setAcademicYear(dto.getAcademicYear());
        profile.setSemester(dto.getSemester());
        profile.setPhone(InputSanitizer.sanitizeNullable(dto.getPhone()));
        profile.setBio(InputSanitizer.sanitizeNullable(dto.getBio()));
        studentProfileRepository.save(profile);

        auditService.log(managed, "PROFILE_UPDATED", "StudentProfile", profile.getId().toString(),
                "Student updated profile details", ipAddress);
        return managed;
    }

    @Override
    @Transactional
    public void toggleUserEnabled(Long targetUserId, User superAdmin, String ipAddress) {
        if (superAdmin.getRole() != UserRole.SUPER_ADMIN) {
            throw new UnauthorizedActionException("Super Admin privileges required.");
        }
        User target = getUserById(targetUserId);
        if (target.getId().equals(superAdmin.getId())) {
            throw new BusinessValidationException("You cannot disable your own Super Admin account.");
        }
        target.setEnabled(!target.isEnabled());
        userRepository.save(target);

        auditService.log(superAdmin, "USER_STATUS_TOGGLED", "User", target.getId().toString(),
                "User " + target.getEmail() + " enabled=" + target.isEnabled(), ipAddress);
    }

    @Override
    @Transactional
    public void verifyStudentManually(Long targetUserId, User superAdmin, String ipAddress) {
        if (superAdmin.getRole() != UserRole.SUPER_ADMIN) {
            throw new UnauthorizedActionException("Super Admin privileges required.");
        }
        User target = getUserById(targetUserId);
        target.setEmailVerified(true);
        target.setEnabled(true);
        userRepository.save(target);

        auditService.log(superAdmin, "USER_VERIFIED_MANUALLY", "User", target.getId().toString(),
                "Super Admin verified user " + target.getEmail(), ipAddress);
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformStatsDto getPublicPlatformStats() {
        long activeClubs = clubRepository.countByStatus(ClubStatus.ACTIVE);
        long publishedEvents = eventRepository.countByStatusIn(EnumSet.of(
                EventStatus.PUBLISHED,
                EventStatus.REGISTRATION_OPEN,
                EventStatus.REGISTRATION_CLOSED,
                EventStatus.ONGOING,
                EventStatus.COMPLETED
        ));
        long registeredStudents = userRepository.countByRole(UserRole.STUDENT);
        long confirmedRegistrations = registrationRepository.countByStatus(RegistrationStatus.CONFIRMED);
        return new PlatformStatsDto(activeClubs, publishedEvents, registeredStudents, confirmedRegistrations);
    }
}
