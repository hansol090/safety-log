package com.safetylog.entity;

import jakarta.persistence.*;

// 점검표의 점검 항목 한 줄
@Entity
@Table(name = "checklist_items")
public class ChecklistItem {

    // 항목 ID
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 소속 점검표
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private ChecklistTemplate template;

    // 화면에 보이는 순서 (1부터)
    @Column(nullable = false)
    private int seq;

    // 점검 내용
    @Column(nullable = false, length = 200)
    private String content;

    // JPA 기본 생성자
    protected ChecklistItem() {
    }

    // 항목 생성 (점검표에서만 만듦)
    ChecklistItem(ChecklistTemplate template, int seq, String content) {
        this.template = template;
        this.seq = seq;
        this.content = content;
    }

    public Long getId() {
        return id;
    }

    public int getSeq() {
        return seq;
    }

    public String getContent() {
        return content;
    }
}
