package com.safetylog.dto;

import com.safetylog.entity.Site;

// 사업장 응답
public record SiteResponse(
    // 사업장 ID
    Long id,
    // 사업장 이름
    String name,
    // 주소
    String address
) {
    // 엔티티 → 응답 변환
    public static SiteResponse from(Site site) {
        return new SiteResponse(site.getId(), site.getName(), site.getAddress());
    }
}
