package com.safetylog.repository;

import com.safetylog.entity.Notification;
import com.safetylog.entity.NotificationType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// 알림 조회·저장
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // 같은 사람·종류·사업장·기간 알림이 이미 있는지 (예약 작업을 다시 돌려도 중복 안 만들기)
    boolean existsByUserIdAndTypeAndSiteIdAndPeriodKey(Long userId, NotificationType type, Long siteId,
                                                       String periodKey);

    // 내 알림 최신순 (개수 제한은 Pageable로)
    List<Notification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    // 안 읽은 알림 수 (화면 종 모양 숫자)
    long countByUserIdAndReadAtIsNull(Long userId);

    // 내 알림 하나 (다른 사람 알림이면 비어 있음 → 404)
    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    // 내 안 읽은 알림을 한 번에 읽음 처리 (한 건씩 바꾸지 않고 UPDATE 한 번)
    @Modifying(clearAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.user.id = :userId and n.readAt is null")
    int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
