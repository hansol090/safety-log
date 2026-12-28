package com.safetylog.service;

import com.safetylog.dto.NotificationResponse;
import com.safetylog.entity.Notification;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.NotificationRepository;
import com.safetylog.security.LoginUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

// 내 알림 보기·읽음 처리 (항상 토큰의 사용자 ID로만 조회해서 남의 알림은 보이지 않음)
@Service
@Transactional(readOnly = true)
public class NotificationService {

    // 한 번에 보여 줄 최근 알림 수
    private static final int LIST_SIZE = 50;

    // 알림 저장소
    private final NotificationRepository notificationRepository;
    // 서버 시계
    private final Clock clock;

    public NotificationService(NotificationRepository notificationRepository, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    // 내 최근 알림 50개와 안 읽은 수
    public NotificationResponse.ListResponse list(LoginUser loginUser) {
        var items = notificationRepository
                .findByUserIdOrderByCreatedAtDescIdDesc(loginUser.id(), PageRequest.of(0, LIST_SIZE)).stream()
                .map(NotificationResponse::of).toList();
        return new NotificationResponse.ListResponse(notificationRepository.countByUserIdAndReadAtIsNull(loginUser.id()),
                items);
    }

    // 알림 하나 읽음 (남의 알림이면 404)
    @Transactional
    public NotificationResponse read(LoginUser loginUser, Long id) {
        Notification notification = notificationRepository.findByIdAndUserId(id, loginUser.id())
                .orElseThrow(() -> new CustomException(ErrorCode.NOTIFICATION_NOT_FOUND));
        notification.markRead(LocalDateTime.now(clock));
        return NotificationResponse.of(notification);
    }

    // 내 알림 모두 읽음, 바뀐 개수를 돌려줌
    @Transactional
    public int readAll(LoginUser loginUser) {
        return notificationRepository.markAllRead(loginUser.id(), LocalDateTime.now(clock));
    }
}
