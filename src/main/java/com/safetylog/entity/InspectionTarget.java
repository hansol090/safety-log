package com.safetylog.entity;

// 점검 대상: 구역(라인·창고)인지 장비인지
public enum InspectionTarget {
    // 구역 점검 (손으로 쓰던 일일 점검일지)
    ZONE,
    // 장비 점검 (반입·일일·주간·월간)
    EQUIPMENT
}
