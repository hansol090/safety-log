package com.safetylog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.safetylog.entity.RiskAssessment;
import com.safetylog.entity.RiskItem;
import com.safetylog.entity.RiskLevel;

import java.time.LocalDate;
import java.util.List;

// 위험성평가 응답 (목록은 등급별 개수만, 상세는 항목 포함)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RiskAssessmentResponse(
        Long id,
        Long siteId,
        String siteName,
        String zoneName,
        String title,
        String assessorName,
        LocalDate assessedOn,
        int itemCount,
        // 높음 이상(HIGH + VERY_HIGH) 항목 수
        long highCount,
        // 보통 항목 수
        long mediumCount,
        List<Item> items
) {
    // 항목 하나
    public record Item(int seq, String task, String hazard, int frequency, int severity, int score,
                       RiskLevel level, String measure, Integer residualFrequency, Integer residualSeverity,
                       Integer residualScore, RiskLevel residualLevel) {
        static Item from(RiskItem i) {
            return new Item(i.getSeq(), i.getTask(), i.getHazard(), i.getFrequency(), i.getSeverity(), i.getScore(),
                    i.getLevel(), i.getMeasure(), i.getResidualFrequency(), i.getResidualSeverity(),
                    i.getResidualScore(), i.getResidualScore() == null ? null : RiskLevel.of(i.getResidualScore()));
        }
    }

    // 목록용
    public static RiskAssessmentResponse summary(RiskAssessment r) {
        return of(r, null);
    }

    // 상세용
    public static RiskAssessmentResponse detail(RiskAssessment r) {
        return of(r, r.getItems().stream().map(Item::from).toList());
    }

    // 공통 변환
    private static RiskAssessmentResponse of(RiskAssessment r, List<Item> items) {
        return new RiskAssessmentResponse(r.getId(), r.getSite().getId(), r.getSite().getName(),
                r.getZone() == null ? null : r.getZone().getName(), r.getTitle(), r.getAssessor().getName(),
                r.getAssessedOn(), r.getItems().size(),
                r.countByLevel(RiskLevel.HIGH) + r.countByLevel(RiskLevel.VERY_HIGH),
                r.countByLevel(RiskLevel.MEDIUM), items);
    }
}
