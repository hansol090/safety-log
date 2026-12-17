package com.safetylog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// 위험성평가 작성 요청 (빈도·강도 범위와 대책 규칙은 엔티티가 검사)
public record RiskAssessmentRequest(
        // 사업장
        @NotNull(message = "사업장을 선택해 주세요.")
        Long siteId,

        // 대상 구역 (선택)
        Long zoneId,

        // 제목
        @NotBlank(message = "제목을 적어 주세요.")
        @Size(max = 100, message = "제목은 100자까지 쓸 수 있어요.")
        String title,

        // 항목 (1~50개)
        @NotNull(message = "평가 항목을 입력해 주세요.")
        @Size(min = 1, max = 50, message = "평가 항목은 1개 이상 50개 이하예요.")
        List<@Valid @NotNull Item> items
) {
    // 항목 하나
    public record Item(
            // 작업
            @NotBlank(message = "작업을 적어 주세요.")
            @Size(max = 200, message = "작업은 200자까지 쓸 수 있어요.")
            String task,

            // 위험 요인
            @NotBlank(message = "위험 요인을 적어 주세요.")
            @Size(max = 200, message = "위험 요인은 200자까지 쓸 수 있어요.")
            String hazard,

            // 빈도 1~5
            @NotNull(message = "빈도를 입력해 주세요.")
            Integer frequency,

            // 강도 1~4
            @NotNull(message = "강도를 입력해 주세요.")
            Integer severity,

            // 감소 대책 (보통 이상이면 필수)
            @Size(max = 500, message = "감소 대책은 500자까지 쓸 수 있어요.")
            String measure,

            // 대책 후 빈도·강도 (대책이 있으면 필수)
            Integer residualFrequency,
            Integer residualSeverity
    ) {
    }
}
