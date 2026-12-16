package com.safetylog.entity;

import jakarta.persistence.*;

// 점검 항목 하나에 대한 답 (항목 내용은 점검 당시 그대로 복사해 둠)
@Entity
@Table(name = "inspection_answers")
public class InspectionAnswer {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 어느 점검 기록의 답인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id")
    private Inspection inspection;

    // 항목 순서
    @Column(nullable = false)
    private int seq;

    // 항목 내용 (점검표가 바뀌어도 당시 내용 유지)
    @Column(nullable = false, length = 200)
    private String content;

    // 양호 여부
    @Column(nullable = false)
    private boolean ok;

    // 불량 사유
    @Column(length = 200)
    private String note;

    // 첨부 사진 (선택)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "photo_file_id")
    private StoredFile photo;

    // JPA 기본 생성자
    protected InspectionAnswer() {
    }

    // 점검 기록 안에서만 만들도록 같은 패키지 전용 생성자
    InspectionAnswer(Inspection inspection, int seq, String content, boolean ok, String note, StoredFile photo) {
        this.inspection = inspection;
        this.seq = seq;
        this.content = content;
        this.ok = ok;
        this.note = note;
        this.photo = photo;
    }

    public Long getId() {
        return id;
    }

    public Inspection getInspection() {
        return inspection;
    }

    public int getSeq() {
        return seq;
    }

    public String getContent() {
        return content;
    }

    public boolean isOk() {
        return ok;
    }

    public String getNote() {
        return note;
    }

    public StoredFile getPhoto() {
        return photo;
    }
}
