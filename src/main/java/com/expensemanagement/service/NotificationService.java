package com.expensemanagement.service;

import com.expensemanagement.dao.NotificationDao;
import com.expensemanagement.model.Notification;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationDao notificationDao;
    private final ExecutorService executorService;

    public NotificationService(NotificationDao notificationDao) {
        this.notificationDao = notificationDao;
        this.executorService = Executors.newFixedThreadPool(4);
    }

    public void notifyAsync(Long userId, Long expenseId, String message) {
        if (userId == null || message == null || message.isBlank()) {
            return;
        }
        executorService.submit(() -> {
            try {
                Notification notification = new Notification();
                notification.setUserId(userId);
                notification.setExpenseId(expenseId);
                notification.setMessage(message);
                notification.setRead(false);
                notificationDao.save(notification);
                log.info("Notification saved & email simulated for userId={} expenseId={}", userId, expenseId);
            } catch (Exception e) {
                log.error("Failed to send async notification to userId={} expenseId={}", userId, expenseId, e);
            }
        });
    }

    public List<Notification> getUserNotifications(Long userId) {
        return notificationDao.findByUserId(userId);
    }

    public boolean markAsRead(Long notificationId, Long userId) {
        return notificationDao.markAsRead(notificationId, userId);
    }

    public void shutdown() {
        executorService.shutdown();
    }

}