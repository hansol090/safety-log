package com.safetylog.entity;

// 위험성 등급 (빈도 1~5 × 강도 1~4 = 점수 1~20)
public enum RiskLevel {
    // 낮음 (1~3): 현재 상태로 관리
    LOW,
    // 보통 (4~6): 감소 대책 필요
    MEDIUM,
    // 높음 (8~12): 작업 전 감소 대책 필요
    HIGH,
    // 매우 높음 (15~20): 대책 전 작업 중지 검토
    VERY_HIGH;

    // 점수로 등급 계산
    public static RiskLevel of(int score) {
        if (score >= 15) {
            return VERY_HIGH;
        }
        if (score >= 8) {
            return HIGH;
        }
        if (score >= 4) {
            return MEDIUM;
        }
        return LOW;
    }

    // 감소 대책이 꼭 필요한 등급인지 (보통 이상)
    public boolean needsMeasure() {
        return this != LOW;
    }
}
