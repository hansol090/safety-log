package com.safetylog.dto;

import com.safetylog.entity.EquipmentStatus;

// 점검 화면을 열 때 필요한 정보 (나중에 QR로 장비를 찍으면 이 응답으로 화면을 그림)
public record InspectionFormResponse(
        // 장비 ID
        Long equipmentId,
        // 관리번호
        String manageNo,
        // 현재 장비 상태
        EquipmentStatus equipmentStatus,
        // 이번 점검 기간 키 (예: 2026-W51)
        String periodKey,
        // 이번 기간에 이미 점검했는지 (true면 화면에서 저장 버튼을 막음)
        boolean alreadyInspected,
        // 지금 상태에서 이 점검을 할 수 있는지
        boolean inspectable,
        // 사용할 점검표 (항목 포함)
        ChecklistTemplateResponse template
) {
}
