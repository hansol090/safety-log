package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 위험성평가: 사업장(구역)의 작업별 위험 요인 목록
// 협력사가 쓰면 원청 승인을 거쳐야 공유되고, 승인된 뒤에는 고치지 않음 (다시 평가하면 새로 만듦)
@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 사업장
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id")
    private Site site;

    // 대상 구역 (선택)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id")
    private Zone zone;

    // 제목
    @Column(nullable = false, length = 100)
    private String title;

    // 평가자
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessor_id")
    private User assessor;

    // 작성 회사 (협력사는 자기 회사 평가만 고치고, 승인 전에는 자기 회사 것만 봄)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    // 상태 (승인 대기·반려·승인)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RiskStatus status;

    // 마지막으로 승인·반려한 사람
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    // 마지막 검토 시각
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    // 검토 의견 (반려 사유)
    @Column(name = "review_comment", length = 500)
    private String reviewComment;

    // 낙관적 락: 두 사람이 동시에 승인·반려하면 늦은 쪽은 409
    @Version
    private long version;

    // 평가일
    @Column(name = "assessed_on", nullable = false)
    private LocalDate assessedOn;

    // 작성 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 항목 (평가와 함께 저장, 순서대로)
    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<RiskItem> items = new ArrayList<>();

    // JPA 기본 생성자
    protected RiskAssessment() {
    }

    // 평가 만들기: 항목마다 점수·등급 계산과 대책 규칙 검사 (입력 순서대로 1번부터)
    // byPrime: 원청이 쓰면 바로 승인, 협력사가 쓰면 승인 대기
    public static RiskAssessment create(Site site, Zone zone, String title, User assessor, Company company,
                                        boolean byPrime, LocalDateTime now, List<RiskItem.Input> inputs) {
        RiskAssessment assessment = new RiskAssessment();
        assessment.site = site;
        assessment.zone = zone;
        assessment.title = title.trim();
        assessment.assessor = assessor;
        assessment.company = company;
        assessment.assessedOn = now.toLocalDate();
        assessment.createdAt = now;
        assessment.addItems(inputs);
        if (byPrime) {
            // 원청이 직접 쓴 평가는 작성자가 곧 승인자
            assessment.status = RiskStatus.APPROVED;
            assessment.reviewedBy = assessor;
            assessment.reviewedAt = now;
        } else {
            assessment.status = RiskStatus.SUBMITTED;
        }
        return assessment;
    }

    // 항목 추가 (순서는 1번부터)
    private void addItems(List<RiskItem.Input> inputs) {
        int seq = 1;
        for (RiskItem.Input input : inputs) {
            items.add(new RiskItem(this, seq++, input));
        }
    }

    // 고치기 1단계: 기존 항목 지우기 (승인된 평가면 409)
    // 같은 순번(seq)으로 다시 넣으면 유니크 제약에 걸리므로, 서비스가 지운 것을 DB에 먼저 반영(flush)한 뒤 2단계를 부름
    public void clearItemsForEdit() {
        if (!status.isEditable()) {
            throw new CustomException(ErrorCode.RISK_NOT_EDITABLE);
        }
        items.clear();
    }

    // 고치기 2단계: 새 내용으로 바꾸고 다시 제출 (평가일은 오늘로)
    public void resubmit(Site site, Zone zone, String title, List<RiskItem.Input> inputs, LocalDateTime now) {
        if (!status.isEditable()) {
            throw new CustomException(ErrorCode.RISK_NOT_EDITABLE);
        }
        this.site = site;
        this.zone = zone;
        this.title = title.trim();
        this.assessedOn = now.toLocalDate();
        addItems(inputs);
        this.status = RiskStatus.SUBMITTED;
    }

    // 원청 승인 (승인 대기가 아니면 409)
    public void approve(User reviewer, LocalDateTime now) {
        requireSubmitted();
        this.status = RiskStatus.APPROVED;
        this.reviewedBy = reviewer;
        this.reviewedAt = now;
        this.reviewComment = null;
    }

    // 원청 반려: 의견 필수 (비어 있으면 400, 승인 대기가 아니면 409)
    public void reject(String comment, User reviewer, LocalDateTime now) {
        if (comment == null || comment.isBlank()) {
            throw new CustomException(ErrorCode.REJECT_REASON_REQUIRED);
        }
        requireSubmitted();
        this.status = RiskStatus.REJECTED;
        this.reviewedBy = reviewer;
        this.reviewedAt = now;
        this.reviewComment = comment.trim();
    }

    // 승인 대기 상태인지 확인 (아니면 409)
    private void requireSubmitted() {
        if (status != RiskStatus.SUBMITTED) {
            throw new CustomException(ErrorCode.INVALID_STATUS_CHANGE);
        }
    }

    // 이 평가를 볼 수 있는지: 원청은 전부, 협력사는 승인된 것 + 자기 회사 것
    public boolean isVisibleTo(Role role, Long companyId) {
        return role != Role.CONTRACTOR || status == RiskStatus.APPROVED || company.getId().equals(companyId);
    }

    // 지정한 등급의 항목 수 (목록 화면 요약용)
    public long countByLevel(RiskLevel level) {
        return items.stream().filter(item -> item.getLevel() == level).count();
    }

    public Long getId() {
        return id;
    }

    public Site getSite() {
        return site;
    }

    public Zone getZone() {
        return zone;
    }

    public String getTitle() {
        return title;
    }

    public User getAssessor() {
        return assessor;
    }

    public Company getCompany() {
        return company;
    }

    public RiskStatus getStatus() {
        return status;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewComment() {
        return reviewComment;
    }

    public LocalDate getAssessedOn() {
        return assessedOn;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<RiskItem> getItems() {
        return items;
    }
}
