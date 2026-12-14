package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// 회사(원청·협력사): 사용자 소속과 조치 담당 회사를 나타냄
@Entity
@Table(name = "companies")
public class Company {

    // 회사 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 회사 이름
    @Column(nullable = false, length = 100)
    private String name;

    // 원청·협력사 구분 (DB에는 이름 문자열로 저장해 enum 순서가 바뀌어도 안전하게)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CompanyType type;

    // 등록 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA가 객체를 만들 때 쓰는 기본 생성자
    protected Company() {
    }

    // 회사 생성 (이름과 구분은 필수)
    public Company(String name, CompanyType type) {
        this.name = name;
        this.type = type;
    }

    // 처음 저장되기 직전에 등록 시각 기록
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public CompanyType getType() {
        return type;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
