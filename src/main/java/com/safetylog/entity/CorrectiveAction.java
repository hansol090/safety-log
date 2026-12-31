package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 조치: 점검 불량 항목(장비 또는 구역) 하나에 대해 원청이 담당 회사에 할당하고, 담당 회사가 조치하면 원청이 확인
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

    // 대상 장비 (장비 점검 불량일 때, 구역이면 null)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    // 대상 구역 (구역 점검 불량일 때, 장비면 null)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id")
    private Zone zone;

    // 조치 담당 회사 (미할당이면 null)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_company_id")
    private Company assigneeCompany;

    // 원청의 지시사항 (선택)
    @Column(length = 500)
    private String instruction;

    // 할당한 사람·시각
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    // 상태
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ActionStatus status;

    // 기한 (미할당이면 null)
    @Column(name = "due_date")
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

    // 장비 점검 불량 → 미할당 조치 (원청이 할당해야 협력사에 보임)
    public static CorrectiveAction unassigned(InspectionAnswer answer, Equipment equipment, LocalDateTime now) {
        CorrectiveAction action = new CorrectiveAction();
        action.answer = answer;
        action.equipment = equipment;
        action.status = ActionStatus.UNASSIGNED;
        action.createdAt = now;
        return action;
    }

    // 구역 점검 불량 → 미할당 조치
    public static CorrectiveAction unassignedForZone(InspectionAnswer answer, Zone zone, LocalDateTime now) {
        CorrectiveAction action = new CorrectiveAction();
        action.answer = answer;
        action.zone = zone;
        action.status = ActionStatus.UNASSIGNED;
        action.createdAt = now;
        return action;
    }

    // 장비 불량을 바로 반입 회사에 요청한 조치 (할당 기능 전에 만든 조치와 같은 모양, 샘플·테스트 데이터용)
    public static CorrectiveAction request(InspectionAnswer answer, Equipment equipment, LocalDate dueDate,
                                           LocalDateTime now) {
        CorrectiveAction action = unassigned(answer, equipment, now);
        action.assigneeCompany = equipment.getOwnerCompany();
        action.status = ActionStatus.REQUESTED;
        action.dueDate = dueDate;
        return action;
    }

    // 생성 이력 (점검자가 만든 것으로 기록, 지금 상태로 시작)
    public ActionHistory createdHistory(User inspector, LocalDateTime now) {
        String comment = status == ActionStatus.UNASSIGNED ? "점검 불량 등록 (할당 대기)" : "점검 불량으로 요청";
        return new ActionHistory(this, null, status, inspector, comment, now);
    }

    // 원청 할당: 미할당 → 요청 (담당 회사·기한 필수, 기한은 오늘 이후, 지시사항은 선택)
    public ActionHistory assign(Company company, LocalDate dueDate, String instruction, User user,
                                LocalDate today, LocalDateTime now) {
        if (dueDate == null || dueDate.isBefore(today)) {
            throw new CustomException(ErrorCode.INVALID_DUE_DATE);
        }
        // 상태 검사를 먼저 해서 이미 할당된 조치면 내용을 바꾸지 않음 (409)
        // 이력 메모에는 담당 회사만 (지시사항은 조치에 따로 저장, 메모 500자 제한을 넘지 않게)
        ActionHistory history = changeStatus(ActionStatus.REQUESTED, user, company.getName() + "에 할당", now);
        this.assigneeCompany = company;
        this.dueDate = dueDate;
        this.instruction = blankToNull(instruction);
        this.assignedBy = user;
        this.assignedAt = now;
        return history;
    }

    // 이 조치를 볼 수 있는지: 원청은 전부, 협력사는 자기 회사에 할당된 것만
    public boolean isVisibleTo(Role role, Long companyId) {
        return role != Role.CONTRACTOR || isAssignedTo(companyId);
    }

    // 이 회사에 할당된 조치인지 (미할당이면 false)
    public boolean isAssignedTo(Long companyId) {
        return assigneeCompany != null && assigneeCompany.getId().equals(companyId);
    }

    // 조치가 있는 사업장 (장비면 장비의 사업장, 구역이면 구역의 사업장)
    public Site getSite() {
        return equipment != null ? equipment.getSite() : zone.getSite();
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

    // 기한이 지났는지 (확인완료된 조치와 아직 기한이 없는 미할당 조치는 지연이 아님)
    public boolean isOverdue(LocalDate today) {
        return status != ActionStatus.VERIFIED && dueDate != null && dueDate.isBefore(today);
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

    public Zone getZone() {
        return zone;
    }

    public String getInstruction() {
        return instruction;
    }

    public User getAssignedBy() {
        return assignedBy;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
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
