package com.zigzag.sizz.reservations.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReservationNotificationDispatcher {
    private final ReservationNotificationService notifications;

    public ReservationNotificationDispatcher(ReservationNotificationService notifications) {
        this.notifications = notifications;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void dispatchAfterCommit(ReservationNotificationQueued event) {
        notifications.deliver(event.notificationId());
    }

    @Scheduled(fixedDelayString = "${reservation.notifications.retry-delay-ms:60000}")
    public void retryReadyNotifications() {
        notifications.findReadyForRetry().forEach(notifications::deliver);
    }
}