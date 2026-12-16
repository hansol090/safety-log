package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 조치 요청: 점검 불량 항목 하나에 대해 담당 회사가 조치하고 원청이 확인
@Entity
@Table(name = "corrective_actions")
public class CorrectiveAction {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 불량 항목
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "answer_id")
    private InspectionAnswer answer;

    // 대상 장비
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    // 조치 담당 회사
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_company_id")
    private Company assigneeCompany;

    // 상태
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ActionStatus status;

    // 기한
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    // 조치 내용
    @Column(name = "action_note", length = 500)
    private String actionNote;

    // 조치 사진
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "action_photo_file_id")
    private StoredFile actionPhoto;

    // 요청 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 낙관적 락 버전
    @Version
    private long version;

    // JPA 기본 생성자
    protected CorrectiveAction() {
    }

    // 불량 항목으로 조치 요청 만들기 (담당은 장비를 반입한 회사)
    public static CorrectiveAction request(InspectionAnswer answer, Equipment equipment, LocalDate dueDate,
                                           LocalDateTime now) {
        CorrectiveAction action = new CorrectiveAction();
        action.answer = answer;
        action.equipment = equipment;
        action.assigneeCompany = equipment.getOwnerCompany();
        action.status = ActionStatus.REQUESTED;
        action.dueDate = dueDate;
        action.createdAt = now;
        return action;
    }

    // 생성 이력 (점검자가 요청한 것으로 기록)
    public ActionHistory createdHistory(User inspector, LocalDateTime now) {
        return new ActionHistory(this, null, ActionStatus.REQUESTED, inspector, "점검 불량으로 자동 요청", now);
    }

    // 착수: 요청 → 조치중 (조치완료 → 조치중은 반려로만 가능하므로 여기서는 요청 상태만 허용)
    public ActionHistory start(User user, LocalDateTime now) {
        if (status != ActionStatus.REQUESTED) {
            throw new CustomException(ErrorCode.INVALID_STATUS_CHANGE);
        }
        return changeStatus(ActionStatus.IN_PROGRESS, user, null, now);
    }

    // 조치완료: 조치 내용은 필수, 사진은 선택
    public ActionHistory complete(String note, StoredFile photo, User user, LocalDateTime now) {
        if (note == null || note.isBlank()) {
            throw new CustomException(ErrorCode.ACTION_NOTE_REQUIRED);
        }
        // 상태 검사를 먼저 해서 순서가 틀리면 내용을 바꾸지 않음
        ActionHistory history = changeStatus(ActionStatus.DONE, user, null, now);
        this.actionNote = note.trim();
        this.actionPhoto = photo;
        return history;
    }

    // 확인완료: 원청이 조치를 확인
    public ActionHistory verify(String comment, User user, LocalDateTime now) {
        return changeStatus(ActionStatus.VERIFIED, user, blankToNull(comment), now);
    }

    // 반려: 조치완료 → 조치중, 사유 필수
    public ActionHistory reject(String reason, User user, LocalDateTime now) {
        if (reason == null || reason.isBlank()) {
            throw new CustomException(ErrorCode.REJECT_REASON_REQUIRED);
        }
        if (status != ActionStatus.DONE) {
            throw new CustomException(ErrorCode.INVALID_STATUS_CHANGE);
        }
        return changeStatus(ActionStatus.IN_PROGRESS, user, reason.trim(), now);
    }

    // 기한이 지났는지 (확인완료된 조치는 지연이 아님)
    public boolean isOverdue(LocalDate today) {
        return status != ActionStatus.VERIFIED && dueDate.isBefore(today);
    }

    // 상태 변경 공통: 규칙 검사 후 이력 한 줄 반환
    private ActionHistory changeStatus(ActionStatus next, User user, String comment, LocalDateTime now) {
        if (!status.canChangeTo(next)) {
            throw new CustomException(ErrorCode.INVALID_STATUS_CHANGE);
        }
        ActionStatus before = status;
        status = next;
        return new ActionHistory(this, before, next, user, comment, now);
    }

    // 공백만 있는 글은 없는 것으로
    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    public Long getId() {
        return id;
    }

    public InspectionAnswer getAnswer() {
        return answer;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public Company getAssigneeCompany() {
        return assigneeCompany;
    }

    public ActionStatus getStatus() {
        return status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public String getActionNote() {
        return actionNote;
    }

    public StoredFile getActionPhoto() {
        return actionPhoto;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public long getVersion() {
        return version;
    }
}
