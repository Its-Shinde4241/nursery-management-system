package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.NotificationRepo;
import com.app.nurseryServer.model.Notification;
import com.app.nurseryServer.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepo notificationRepo;

    public NotificationService(NotificationRepo notificationRepo) {
        this.notificationRepo = notificationRepo;
    }

    public void createNotification(User user, String title, String message) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setIsRead(false);
        notificationRepo.save(notification);
    }

    public Page<Notification> getUserNotifications(String userId, Pageable pageable) {
        return notificationRepo.findByUserId(userId, pageable);
    }

    public List<Notification> getUnreadNotifications(String userId) {
        return notificationRepo.findByUserIdAndIsReadFalse(userId);
    }

    public Notification getNotificationById(UUID id) {
        return notificationRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found"));
    }

    public Notification getNotificationByNotificationId(String notificationId) {
        return notificationRepo.findByNotificationId(notificationId)
                .orElseThrow(() -> new RuntimeException("Notification not found: " + notificationId));
    }

    public Notification markAsRead(UUID id) {
        Notification notification = getNotificationById(id);
        notification.setIsRead(true);
        return notificationRepo.save(notification);
    }

    public void deleteNotification(UUID id) {
        if (!notificationRepo.existsById(id)) {
            throw new RuntimeException("Notification not found");
        }
        notificationRepo.deleteById(id);
    }

    public void deleteUserNotifications(String userId) {
        notificationRepo.deleteByUserId(userId);
    }
}
