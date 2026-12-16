package com.safetylog.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

// 조치 상태 변경 이력 한 줄 (저장 후 수정 불가: @Immutable이라 값을 바꿔도 UPDATE가 나가지 않음)
@Entity
@Immutable
@Table(name = "action_histories")
public class ActionHistory {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 어느 조치의 이력인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "action_id")
    private CorrectiveAction action;

    // 바뀌기 전 상태 (처음 생성이면 null)
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private ActionStatus fromStatus;

    // 바뀐 상태
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20)
    private ActionStatus toStatus;

    // 바꾼 사람
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    // 메모 (반려 사유, 확인 의견 등)
    @Column(length = 500)
    private String comment;

    // 바뀐 시각
    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    // JPA 기본 생성자
    protected ActionHistory() {
    }

    // 조치 엔티티에서만 만들도록 같은 패키지 전용
    ActionHistory(CorrectiveAction action, ActionStatus fromStatus, ActionStatus toStatus, User changedBy,
                  String comment, LocalDateTime changedAt) {
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.comment = comment;
        this.changedAt = changedAt;
    }

    public Long getId() {
        return id;
    }

    public ActionStatus getFromStatus() {
        return fromStatus;
    }

    public ActionStatus getToStatus() {
        return toStatus;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
