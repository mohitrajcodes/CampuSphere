package com.campussphere.service;

import com.campussphere.dto.CoordinatorActivationDto;
import com.campussphere.dto.PasswordChangeDto;
import com.campussphere.dto.StudentRegistrationDto;
import com.campussphere.entity.EmailVerificationToken;
import com.campussphere.entity.User;

public interface AuthService {

    User registerStudent(StudentRegistrationDto dto, String ipAddress);

    void verifyStudentEmail(String token, String ipAddress);

    void resendVerificationEmail(String email, String ipAddress);

    EmailVerificationToken validateCoordinatorActivationToken(String token);

    User activateCoordinatorAccount(CoordinatorActivationDto dto, String ipAddress);

    void changePassword(User user, PasswordChangeDto dto, String ipAddress);

    String createCoordinatorActivationToken(User coordinatorUser);
}
