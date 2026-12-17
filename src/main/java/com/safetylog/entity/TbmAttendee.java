package com.safetylog.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// TBM 참석자 (작업자는 계정이 없을 수 있어 이름·소속을 글자로 저장)
@Entity
@Table(name = "tbm_attendees")
public class TbmAttendee {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 어느 TBM의 참석자인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tbm_id")
    private TbmLog tbm;

    // 이름
    @Column(nullable = false, length = 30)
    private String name;

    // 소속
    @Column(name = "company_name", nullable = false, length = 100)
    private String companyName;

    // 참석 확인 시각
    @Column(name = "checked_at", nullable = false)
    private LocalDateTime checkedAt;

    // JPA 기본 생성자
    protected TbmAttendee() {
    }

    // TBM 안에서만 만들도록 같은 패키지 전용
    TbmAttendee(TbmLog tbm, String name, String companyName, LocalDateTime checkedAt) {
        this.tbm = tbm;
        this.name = name;
        this.companyName = companyName;
        this.checkedAt = checkedAt;
    }

    // 같은 사람인지 (이름과 소속이 모두 같으면 같은 사람으로 봄)
    boolean isSamePerson(String otherName, String otherCompany) {
        return name.equals(otherName) && companyName.equals(otherCompany);
    }

    public String getName() {
        return name;
    }

    public String getCompanyName() {
        return companyName;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }
}
