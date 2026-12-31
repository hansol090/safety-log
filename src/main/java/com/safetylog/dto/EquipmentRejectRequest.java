package com.safetylog.dto;

import jakarta.validation.constraints.Size;

// 장비 신청 반려 요청 (사유가 비어 있는지는 엔티티가 검사)
public record EquipmentRejectRequest(
    // 반려 사유
    @Size(max = 500, message = "500자까지 쓸 수 있어요.")
    String reason
) {}
