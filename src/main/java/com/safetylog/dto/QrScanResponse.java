package com.safetylog.dto;

import com.safetylog.entity.EquipmentStatus;
import com.safetylog.entity.InspectionCycle;

import java.time.LocalDate;
import java.util.List;

// QR을 찍었을 때 보여 줄 장비 정보와 주기별 점검 상태 (여기서 주기를 고르면 점검 화면으로 이동)
public record QrScanResponse(
        Long equipmentId,
        String manageNo,
        String model,
        String typeName,
        String siteName,
        String ownerCompanyName,
        EquipmentStatus status,
        // 법정 정기검사 만료일과, 30일 안에 만료되거나 이미 지났는지
        LocalDate legalInspectionDue,
        boolean legalInspectionDueSoon,
        // 아직 확인완료되지 않은 조치 수 (사용 중지 이유를 바로 알 수 있게)
        long openActionCount,
        // 사용 중인 점검표가 있는 주기만
        List<CycleStatus> cycles
) {
    // 주기 하나의 상태
    public record CycleStatus(
            InspectionCycle cycle,
            // 이 주기에 쓸 점검표
            Long templateId,
            String templateName,
            // 이번 기간 키 (예: 2026-W52)
            String periodKey,
            // 이번 기간에 이미 점검했는지
            boolean alreadyInspected,
            // 지금 이 사용자가 이 점검을 할 수 있는지 (장비 상태 + 역할 + 이미 했는지)
            boolean inspectable
    ) {
    }
}
