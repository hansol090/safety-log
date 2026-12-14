package com.safetylog.entity;

// 점검 주기
public enum InspectionCycle {
    // 반입 점검 (장비가 사업장에 들어올 때 한 번, 장비에만 있음)
    ENTRY,
    // 일일 점검
    DAILY,
    // 주간 점검
    WEEKLY,
    // 월간 점검
    MONTHLY
}
