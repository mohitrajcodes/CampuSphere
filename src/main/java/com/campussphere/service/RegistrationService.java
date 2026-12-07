package com.campussphere.service;

import com.campussphere.entity.EventRegistration;
import com.campussphere.entity.User;

import java.util.List;

public interface RegistrationService {

    EventRegistration registerStudentForEvent(User student, Long eventId, String notes, String ipAddress);

    EventRegistration cancelRegistration(User student, Long registrationId, String reason, String ipAddress);

    List<EventRegistration> getStudentRegistrations(Long studentId);

    boolean isStudentRegisteredForEvent(Long eventId, Long studentId);

    EventRegistration getRegistrationForStudent(User student, Long registrationId);
}
