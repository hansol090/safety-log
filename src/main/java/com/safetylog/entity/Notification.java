package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// 알림 한 건: 한 사람에게, 한 사업장의, 한 기간 일을 알림
@Entity
@Table(name = "notifications")
public class Notification {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 받는 사람
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    // 알림 종류
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NotificationType type;

    // 사업장
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id")
    private Site site;

    // 기간 키 (중복 방지 기준)
    @Column(name = "period_key", nullable = false, length = 10)
    private String periodKey;

    // 제목
    @Column(nullable = false, length = 100)
    private String title;

    // 내용
    @Column(nullable = false, length = 1000)
    private String message;

    // 만든 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 읽은 시각
    @Column(name = "read_at")
    private LocalDateTime readAt;

    // JPA 기본 생성자
    protected Notification() {
    }

    // 알림 만들기 (내용이 칸 길이를 넘으면 잘라서 저장이 실패하지 않게)
    public Notification(User user, NotificationType type, Site site, String periodKey, String title,
                        String message, LocalDateTime now) {
        this.user = user;
        this.type = type;
        this.site = site;
        this.periodKey = periodKey;
        this.title = cut(title, 100);
        this.message = cut(message, 1000);
        this.createdAt = now;
    }

    // 읽음 처리 (이미 읽었으면 처음 읽은 시각 유지)
    public void markRead(LocalDateTime now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    // 최대 길이를 넘으면 끝을 "…"로 바꿔 자름
    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public NotificationType getType() {
        return type;
    }

    public Site getSite() {
        return site;
    }

    public String getPeriodKey() {
        return periodKey;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public boolean isRead() {
        return readAt != null;
    }
}
