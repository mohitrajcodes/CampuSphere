package com.campussphere.service;

import com.campussphere.entity.Notification;
import com.campussphere.entity.User;
import com.campussphere.enums.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface NotificationService {

    Notification notifyUser(User user, String title, String message, NotificationType type, String referenceUrl, boolean sendEmail);

    List<Notification> getRecentNotifications(Long userId);

    Page<Notification> getUserNotifications(Long userId, Pageable pageable);

    long countUnread(Long userId);

    void markAsRead(Long notificationId, Long userId);

    void markAllAsRead(Long userId);
}
