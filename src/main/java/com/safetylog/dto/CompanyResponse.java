package com.safetylog.dto;

import com.safetylog.entity.Company;
import com.safetylog.entity.CompanyType;

// 회사 목록 응답 (엔티티를 그대로 내보내지 않고 필요한 값만 담음)
public record CompanyResponse(
    // 회사 ID
    Long id,
    // 회사 이름
    String name,
    // 원청·협력사 구분
    CompanyType type
) {
    // 엔티티 → 응답 변환
    public static CompanyResponse from(Company company) {
        return new CompanyResponse(company.getId(), company.getName(), company.getType());
    }
}
