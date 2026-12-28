package com.safetylog.dto;

import com.safetylog.entity.Notification;
import com.safetylog.entity.NotificationType;

import java.time.LocalDateTime;
import java.util.List;

// 알림 한 건 응답
public record NotificationResponse(
        Long id,
        NotificationType type,
        Long siteId,
        String periodKey,
        String title,
        String message,
        boolean read,
        LocalDateTime createdAt
) {
    // 엔티티 → 응답
    public static NotificationResponse of(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getSite().getId(), n.getPeriodKey(), n.getTitle(),
                n.getMessage(), n.isRead(), n.getCreatedAt());
    }

    // 내 알림 목록 + 안 읽은 수
    public record ListResponse(long unreadCount, List<NotificationResponse> items) {
    }
}
