package com.safetylog.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(
    name = "users",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_users_email",
            columnNames = "email"
        )
    }
)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String email;

    // 평문 비밀번호가 아닌 BCrypt 해시를 저장할 필드
    @JsonIgnore
    @Column(name = "password", nullable = false, length = 255)
    private String password;

    // 역할 (관리자·점검자·협력사), DB에는 이름 문자열로 저장
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    // 소속 회사 (필요할 때만 불러오도록 지연 로딩)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected User() {
    }

    // 사용자 생성 (비밀번호는 BCrypt로 암호화된 값을 받음)
    public User(String name, String email, String password, Role role, Company company) {
        this.name = name;
        this.email = email;
        this.password = password;
        this.role = role;
        this.company = company;
    }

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

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public Role getRole() {
        return role;
    }

    public Company getCompany() {
        return company;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // 비밀번호 변경 (BCrypt로 암호화된 값을 받음)
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }
}