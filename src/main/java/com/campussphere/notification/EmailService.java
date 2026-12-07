package com.campussphere.notification;

public interface EmailService {

    boolean sendEmail(String to, String subject, String bodyText);
}
