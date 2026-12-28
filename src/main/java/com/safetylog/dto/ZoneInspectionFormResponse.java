package com.safetylog.dto;

// 구역 점검 화면 정보: 구역, 이번 기간, 이미 점검했는지, 사용할 점검표
public record ZoneInspectionFormResponse(
        Long zoneId,
        String zoneName,
        String siteName,
        String periodKey,
        boolean done,
        ChecklistTemplateResponse template
) {
}
