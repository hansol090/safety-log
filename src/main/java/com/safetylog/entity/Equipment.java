package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 장비 대장의 장비 한 대
@Entity
@Table(name = "equipment")
public class Equipment {

    // 장비 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 들어와 있는 사업장
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    // 장비 종류
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "type_id", nullable = false)
    private EquipmentType type;

    // 관리번호 (장비에 붙이는 번호, 중복 불가)
    @Column(name = "manage_no", nullable = false, length = 30, unique = true)
    private String manageNo;

    // 모델명 (선택)
    @Column(length = 100)
    private String model;

    // 장비를 반입한 회사
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_company_id", nullable = false)
    private Company ownerCompany;

    // 상태 (DB에는 이름 문자열로 저장)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EquipmentStatus status;

    // QR 토큰 (QR에는 장비 번호 대신 추측할 수 없는 무작위 값을 넣음, 재발급하면 이전 QR은 무효)
    @Column(name = "qr_token", length = 32, unique = true)
    private String qrToken;

    // 법정 정기검사 만료일 (선택)
    @Column(name = "legal_inspection_due")
    private LocalDate legalInspectionDue;

    // 등록 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // 낙관적 락: 저장할 때 버전이 다르면(그사이 누가 바꿨으면) 예외 → 동시 상태 변경 중 한 명만 성공
    @Version
    private long version;

    // JPA 기본 생성자
    protected Equipment() {
    }

    // 원청 직접 등록: 승인 절차 없이 바로 반입 대기 (반입 점검을 통과해야 사용 가능)
    public Equipment(Site site, EquipmentType type, String manageNo, String model,
                     Company ownerCompany, LocalDate legalInspectionDue) {
        this(site, type, manageNo, model, ownerCompany, legalInspectionDue, EquipmentStatus.PENDING_ENTRY);
        // 승인이 필요 없으니 QR 토큰도 바로 발급
        this.qrToken = QrToken.generate();
    }

    // 상태를 정해서 만드는 내부 생성자
    private Equipment(Site site, EquipmentType type, String manageNo, String model,
                      Company ownerCompany, LocalDate legalInspectionDue, EquipmentStatus status) {
        this.site = site;
        this.type = type;
        this.manageNo = manageNo;
        this.model = model;
        this.ownerCompany = ownerCompany;
        this.legalInspectionDue = legalInspectionDue;
        this.status = status;
    }

    // 협력사 등록 신청: 승인 대기로 시작, QR은 승인할 때 발급
    public static Equipment requested(Site site, EquipmentType type, String manageNo, String model,
                                      Company ownerCompany, LocalDate legalInspectionDue) {
        return new Equipment(site, type, manageNo, model, ownerCompany, legalInspectionDue,
                EquipmentStatus.APPROVAL_PENDING);
    }

    // 처음 저장되기 직전에 등록 시각 기록
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // 상태 변경: 정해진 방향이 아니면 409(INVALID_STATUS_CHANGE)
    // 규칙을 엔티티 안에 두어, 어느 서비스에서 바꾸든 같은 규칙이 적용되게 함
    public void changeStatus(EquipmentStatus next) {
        if (!status.canChangeTo(next)) {
            throw new CustomException(ErrorCode.INVALID_STATUS_CHANGE);
        }
        this.status = next;
    }

    // 이력 한 줄 만들기 (신청·직접 등록처럼 상태 변경 없이 기록만 할 때)
    public EquipmentApproval log(EquipmentApprovalAction action, String comment, User actor, LocalDateTime at) {
        return new EquipmentApproval(this, action, comment, actor, at);
    }

    // 원청 승인: 반입 대기로 바꾸고 QR 토큰 발급 (승인 대기가 아니면 409)
    public EquipmentApproval approve(User actor, LocalDateTime at) {
        changeStatus(EquipmentStatus.PENDING_ENTRY);
        this.qrToken = QrToken.generate();
        return log(EquipmentApprovalAction.APPROVED, null, actor, at);
    }

    // 원청 반려: 사유 필수 (비어 있으면 400, 승인 대기가 아니면 409)
    public EquipmentApproval reject(String reason, User actor, LocalDateTime at) {
        if (reason == null || reason.isBlank()) {
            throw new CustomException(ErrorCode.REJECT_REASON_REQUIRED);
        }
        changeStatus(EquipmentStatus.REJECTED);
        return log(EquipmentApprovalAction.REJECTED, reason.trim(), actor, at);
    }

    // 반려된 신청을 고쳐서 다시 신청 (반려 상태가 아니면 409)
    public EquipmentApproval resubmit(Site site, EquipmentType type, String manageNo, String model,
                                      LocalDate legalInspectionDue, User actor, LocalDateTime at) {
        changeStatus(EquipmentStatus.APPROVAL_PENDING);
        this.site = site;
        this.type = type;
        this.manageNo = manageNo;
        this.model = model;
        this.legalInspectionDue = legalInspectionDue;
        return log(EquipmentApprovalAction.RESUBMITTED, null, actor, at);
    }

    // 지금 상태에서 이 주기의 점검을 할 수 있는지 (반입 점검은 반입 대기 장비만, 정기 점검은 사용 가능 장비만)
    public boolean canBeInspected(InspectionCycle cycle) {
        return cycle == InspectionCycle.ENTRY
                ? status == EquipmentStatus.PENDING_ENTRY
                : status == EquipmentStatus.AVAILABLE;
    }

    // QR 토큰이 없으면 발급 (토큰 컬럼이 생기기 전에 등록된 장비용)
    // 승인 전·반려된 장비는 QR을 만들 수 없음 (409)
    public String ensureQrToken() {
        requireApproved();
        if (qrToken == null) {
            qrToken = QrToken.generate();
        }
        return qrToken;
    }

    // QR 재발급 (라벨 분실·훼손 시: 새 토큰으로 바꿔 이전 QR은 더 이상 열리지 않게)
    public String reissueQrToken() {
        requireApproved();
        qrToken = QrToken.generate();
        return qrToken;
    }

    // 원청 승인을 거친 장비인지 확인 (아니면 409)
    private void requireApproved() {
        if (!status.isApproved()) {
            throw new CustomException(ErrorCode.EQUIPMENT_NOT_APPROVED);
        }
    }

    // 이 장비를 볼 수 있는지: 협력사 담당자는 자기 회사가 반입한 장비만
    public boolean isVisibleTo(Role role, Long companyId) {
        return role != Role.CONTRACTOR || ownerCompany.getId().equals(companyId);
    }

    public Long getId() {
        return id;
    }

    public Site getSite() {
        return site;
    }

    public EquipmentType getType() {
        return type;
    }

    public String getManageNo() {
        return manageNo;
    }

    public String getModel() {
        return model;
    }

    public Company getOwnerCompany() {
        return ownerCompany;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public String getQrToken() {
        return qrToken;
    }

    public LocalDate getLegalInspectionDue() {
        return legalInspectionDue;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
