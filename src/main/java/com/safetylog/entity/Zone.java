package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// 구역 (사업장 안의 라인·창고 등, 구역 점검의 대상)
@Entity
@Table(name = "zones")
public class Zone {

    // 구역 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 소속 사업장
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    // 구역 이름
    @Column(nullable = false, length = 100)
    private String name;

    // 등록 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 기본 생성자
    protected Zone() {
    }

    // 구역 생성
    public Zone(Site site, String name) {
        this.site = site;
        this.name = name;
    }

    // 처음 저장되기 직전에 등록 시각 기록
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Site getSite() {
        return site;
    }

    public String getName() {
        return name;
    }
}
