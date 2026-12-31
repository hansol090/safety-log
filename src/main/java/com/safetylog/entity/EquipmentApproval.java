package com.safetylog.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

// 장비 승인 이력 한 줄 (저장 후 수정 불가: @Immutable이라 값을 바꿔도 UPDATE가 나가지 않음)
@Entity
@Immutable
@Table(name = "equipment_approvals")
public class EquipmentApproval {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 어느 장비의 이력인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    // 무슨 일이 있었는지
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentApprovalAction action;

    // 반려 사유 등 메모
    @Column(length = 500)
    private String comment;

    // 처리한 사람
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "acted_by")
    private User actedBy;

    // 처리 시각
    @Column(name = "acted_at", nullable = false)
    private LocalDateTime actedAt;

    // JPA 기본 생성자
    protected EquipmentApproval() {
    }

    // 장비 엔티티에서만 만들도록 같은 패키지 전용
    EquipmentApproval(Equipment equipment, EquipmentApprovalAction action, String comment, User actedBy,
                      LocalDateTime actedAt) {
        this.equipment = equipment;
        this.action = action;
        this.comment = comment;
        this.actedBy = actedBy;
        this.actedAt = actedAt;
    }

    public Long getId() {
        return id;
    }

    public EquipmentApprovalAction getAction() {
        return action;
    }

    public String getComment() {
        return comment;
    }

    public User getActedBy() {
        return actedBy;
    }

    public LocalDateTime getActedAt() {
        return actedAt;
    }
}
