package com.safetylog.dto;

import com.safetylog.entity.Equipment;
import com.safetylog.entity.EquipmentStatus;

import java.time.LocalDate;

// 장비 응답 (화면에 바로 쓸 수 있게 사업장·종류·회사 이름까지 담음)
public record EquipmentResponse(
    // 장비 ID
    Long id,
    // 사업장 ID·이름
    Long siteId,
    String siteName,
    // 장비 종류 ID·이름
    Long typeId,
    String typeName,
    // 관리번호
    String manageNo,
    // 모델명
    String model,
    // 반입 회사 ID·이름
    Long ownerCompanyId,
    String ownerCompanyName,
    // 상태
    EquipmentStatus status,
    // 법정 정기검사 만료일
    LocalDate legalInspectionDue
) {
    // 엔티티 → 응답 변환 (사업장·종류·회사는 조회 쿼리에서 함께 가져온 상태여야 추가 쿼리가 없음)
    public static EquipmentResponse from(Equipment e) {
        return new EquipmentResponse(
                e.getId(),
                e.getSite().getId(), e.getSite().getName(),
                e.getType().getId(), e.getType().getName(),
                e.getManageNo(), e.getModel(),
                e.getOwnerCompany().getId(), e.getOwnerCompany().getName(),
                e.getStatus(), e.getLegalInspectionDue());
    }
}
