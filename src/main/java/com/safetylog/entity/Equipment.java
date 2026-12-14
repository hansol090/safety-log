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

    // 장비 등록: 처음에는 항상 반입 대기 (반입 점검을 통과해야 사용 가능)
    public Equipment(Site site, EquipmentType type, String manageNo, String model,
                     Company ownerCompany, LocalDate legalInspectionDue) {
        this.site = site;
        this.type = type;
        this.manageNo = manageNo;
        this.model = model;
        this.ownerCompany = ownerCompany;
        this.legalInspectionDue = legalInspectionDue;
        this.status = EquipmentStatus.PENDING_ENTRY;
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

    public LocalDate getLegalInspectionDue() {
        return legalInspectionDue;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
