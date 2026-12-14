package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// 사업장 (공장 하나 = 사업장 하나)
@Entity
@Table(name = "sites")
public class Site {

    // 사업장 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 사업장을 운영하는 원청 회사
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    // 사업장 이름
    @Column(nullable = false, length = 100)
    private String name;

    // 주소 (선택)
    @Column(length = 255)
    private String address;

    // 등록 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 기본 생성자
    protected Site() {
    }

    // 사업장 생성
    public Site(Company company, String name, String address) {
        this.company = company;
        this.name = name;
        this.address = address;
    }

    // 처음 저장되기 직전에 등록 시각 기록
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
