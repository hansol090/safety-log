package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 위험성평가: 사업장(구역)의 작업별 위험 요인 목록 (만든 뒤에는 고치지 않고, 다시 평가하면 새로 만듦)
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
    public static RiskAssessment create(Site site, Zone zone, String title, User assessor, LocalDateTime now,
                                        List<RiskItem.Input> inputs) {
        RiskAssessment assessment = new RiskAssessment();
        assessment.site = site;
        assessment.zone = zone;
        assessment.title = title.trim();
        assessment.assessor = assessor;
        assessment.assessedOn = now.toLocalDate();
        assessment.createdAt = now;
        int seq = 1;
        for (RiskItem.Input input : inputs) {
            assessment.items.add(new RiskItem(assessment, seq++, input));
        }
        return assessment;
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
