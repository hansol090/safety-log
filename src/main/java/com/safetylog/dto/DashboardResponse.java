package com.safetylog.dto;

import com.safetylog.entity.ActionStatus;
import com.safetylog.entity.EquipmentStatus;
import com.safetylog.service.InspectionProgress;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// 대시보드 응답: 오늘 챙길 일을 한 번에 (협력사는 자기 회사 숫자만)
public record DashboardResponse(
        // 기준일 (서버 기준 오늘)
        LocalDate date,
        // 일일·주간·월간 점검 진행률
        List<InspectionProgress.CycleProgress> inspections,
        // 장비 상태별 대수 (반출 제외)
        Map<EquipmentStatus, Long> equipmentStatus,
        // 끝나지 않은 조치의 상태별 건수
        Map<ActionStatus, Long> openActions,
        // 기한이 지난 조치 (기한이 오래된 순)
        List<OverdueAction> overdueActions,
        // 오늘 TBM
        TbmSummary tbm,
        // 높음 이상 항목이 있는 최근 위험성평가 (승인된 것만, 최대 5건)
        List<RiskHighlight> highRisks,
        // 위험성평가 승인 대기·반려 수
        RiskReview riskReview
) {
    // 위험성평가 검토 현황 (원청: 전체, 협력사: 자기 회사 것)
    public record RiskReview(long submitted, long rejected) {
    }
    // 기한 지난 조치 한 건 (대상은 장비(ID·관리번호) 또는 구역(이름) 중 하나)
    public record OverdueAction(Long id, Long equipmentId, String manageNo, String zoneName, String itemContent,
                                String assigneeCompanyName, ActionStatus status, LocalDate dueDate,
                                long daysOverdue) {
    }

    // 오늘 TBM 요약
    public record TbmSummary(int count, int attendeeCount, List<TbmResponse> logs) {
    }
}
