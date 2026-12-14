package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// 장비 종류 (지게차, 이동식 크레인 …) — 종류마다 주기별 점검표가 따로 있음
@Entity
@Table(name = "equipment_types")
public class EquipmentType {

    // 장비 종류 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 종류 이름 (중복 불가)
    @Column(nullable = false, length = 50, unique = true)
    private String name;

    // 등록 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA 기본 생성자
    protected EquipmentType() {
    }

    // 장비 종류 생성
    public EquipmentType(String name) {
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

    public String getName() {
        return name;
    }
}
