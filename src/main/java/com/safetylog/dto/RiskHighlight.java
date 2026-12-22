package com.safetylog.dto;

import java.time.LocalDate;

// 높음 이상 항목이 있는 위험성평가 요약 (JPQL 집계 결과를 바로 이 모양으로 받음)
public record RiskHighlight(Long assessmentId, String title, LocalDate assessedOn, Long highCount) {
}
