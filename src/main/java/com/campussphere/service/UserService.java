package com.campussphere.service;

import com.campussphere.dto.PlatformStatsDto;
import com.campussphere.dto.StudentProfileUpdateDto;
import com.campussphere.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserService {

    User getUserById(Long userId);

    Page<User> searchStudents(String search, Pageable pageable);

    User updateStudentProfile(User student, StudentProfileUpdateDto dto, String ipAddress);

    void toggleUserEnabled(Long targetUserId, User superAdmin, String ipAddress);

    void verifyStudentManually(Long targetUserId, User superAdmin, String ipAddress);

    PlatformStatsDto getPublicPlatformStats();
}
