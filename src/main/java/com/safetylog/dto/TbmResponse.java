package com.safetylog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.safetylog.entity.TbmLog;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// TBM 일지 응답 (목록은 참석자 수만, 상세는 참석자 명단 포함)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TbmResponse(
        Long id,
        Long siteId,
        String siteName,
        String zoneName,
        String companyName,
        String leaderName,
        LocalDate workDate,
        String workContent,
        String hazards,
        String photoUrl,
        int attendeeCount,
        List<Attendee> attendees,
        LocalDateTime createdAt
) {
    // 참석자 한 명
    public record Attendee(String name, String companyName, LocalDateTime checkedAt) {
    }

    // 목록용
    public static TbmResponse summary(TbmLog t) {
        return of(t, null);
    }

    // 상세용
    public static TbmResponse detail(TbmLog t) {
        return of(t, t.getAttendees().stream()
                .map(a -> new Attendee(a.getName(), a.getCompanyName(), a.getCheckedAt())).toList());
    }

    // 공통 변환
    private static TbmResponse of(TbmLog t, List<Attendee> attendees) {
        return new TbmResponse(t.getId(), t.getSite().getId(), t.getSite().getName(),
                t.getZone() == null ? null : t.getZone().getName(),
                t.getCompany().getName(), t.getLeader().getName(), t.getWorkDate(), t.getWorkContent(),
                t.getHazards(), t.getPhoto() == null ? null : "/api/files/" + t.getPhoto().getFileKey(),
                t.getAttendees().size(), attendees, t.getCreatedAt());
    }
}
