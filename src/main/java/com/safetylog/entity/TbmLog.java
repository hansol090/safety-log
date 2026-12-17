package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// TBM 일지: 작업 시작 전 회의 기록 (작업 내용, 위험 요인과 대책, 참석자, 사진)
@Entity
@Table(name = "tbm_logs")
public class TbmLog {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 사업장
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id")
    private Site site;

    // 작업 구역 (선택)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id")
    private Zone zone;

    // 작업팀 소속 회사 (작성자 회사)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    // 진행자(작성자)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leader_id")
    private User leader;

    // 작업일 (서버 시계 기준 오늘)
    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    // 오늘 작업 내용
    @Column(name = "work_content", nullable = false, length = 500)
    private String workContent;

    // 위험 요인과 대책
    @Column(nullable = false, length = 1000)
    private String hazards;

    // 회의 사진
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "photo_file_id")
    private StoredFile photo;

    // 작성 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 참석자 (TBM과 함께 저장)
    @OneToMany(mappedBy = "tbm", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<TbmAttendee> attendees = new ArrayList<>();

    // JPA 기본 생성자
    protected TbmLog() {
    }

    // 참석자 입력값
    public record AttendeeInput(String name, String companyName) {
    }

    // TBM 작성: 작업일은 항상 오늘 (지난 날짜로 몰아 쓰기 방지)
    public static TbmLog write(Site site, Zone zone, Company company, User leader, LocalDateTime now,
                               String workContent, String hazards, StoredFile photo, List<AttendeeInput> attendees) {
        TbmLog tbm = new TbmLog();
        tbm.site = site;
        tbm.zone = zone;
        tbm.company = company;
        tbm.leader = leader;
        tbm.workDate = now.toLocalDate();
        tbm.workContent = workContent.trim();
        tbm.hazards = hazards.trim();
        tbm.photo = photo;
        tbm.createdAt = now;
        attendees.forEach(a -> tbm.addAttendee(a, now));
        return tbm;
    }

    // 늦게 온 참석자 추가: 작성자 본인만, 작업 당일에만 (지난 TBM은 기록 그대로 보존)
    public void addLateAttendees(Long userId, LocalDateTime now, List<AttendeeInput> inputs) {
        if (!leader.getId().equals(userId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        if (!workDate.equals(now.toLocalDate())) {
            throw new CustomException(ErrorCode.TBM_LOCKED);
        }
        inputs.forEach(a -> addAttendee(a, now));
    }

    // 참석자 한 명 추가 (같은 이름·소속이 이미 있으면 거절)
    private void addAttendee(AttendeeInput input, LocalDateTime now) {
        String name = input.name().trim();
        String companyName = input.companyName().trim();
        if (attendees.stream().anyMatch(a -> a.isSamePerson(name, companyName))) {
            throw new CustomException(ErrorCode.DUPLICATE_ATTENDEE);
        }
        attendees.add(new TbmAttendee(this, name, companyName, now));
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

    public Company getCompany() {
        return company;
    }

    public User getLeader() {
        return leader;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public String getWorkContent() {
        return workContent;
    }

    public String getHazards() {
        return hazards;
    }

    public StoredFile getPhoto() {
        return photo;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<TbmAttendee> getAttendees() {
        return attendees;
    }
}
