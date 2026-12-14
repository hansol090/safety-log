package com.safetylog.dto;

import com.safetylog.entity.EquipmentType;

// 장비 종류 응답
public record EquipmentTypeResponse(
    // 장비 종류 ID
    Long id,
    // 종류 이름
    String name
) {
    // 엔티티 → 응답 변환
    public static EquipmentTypeResponse from(EquipmentType type) {
        return new EquipmentTypeResponse(type.getId(), type.getName());
    }
}
