package com.safetylog.dto;

import com.safetylog.entity.Zone;

// 구역 응답
public record ZoneResponse(
    // 구역 ID
    Long id,
    // 소속 사업장 ID (지연 로딩이어도 ID는 조회 없이 꺼낼 수 있음)
    Long siteId,
    // 구역 이름
    String name
) {
    // 엔티티 → 응답 변환
    public static ZoneResponse from(Zone zone) {
        return new ZoneResponse(zone.getId(), zone.getSite().getId(), zone.getName());
    }
}
