package com.safetylog.dto;

import com.safetylog.entity.EquipmentApproval;
import com.safetylog.entity.EquipmentApprovalAction;

import java.time.LocalDateTime;

// 장비 승인 이력 한 줄 응답
public record EquipmentApprovalResponse(
    // 이력 ID
    Long id,
    // 무슨 일이 있었는지 (신청·재신청·승인·반려·직접 등록)
    EquipmentApprovalAction action,
    // 반려 사유 등 메모
    String comment,
    // 처리한 사람 이름
    String actedByName,
    // 처리 시각
    LocalDateTime actedAt
) {
    // 엔티티 → 응답 변환 (처리한 사람은 조회 쿼리에서 함께 가져온 상태)
    public static EquipmentApprovalResponse from(EquipmentApproval a) {
        return new EquipmentApprovalResponse(a.getId(), a.getAction(), a.getComment(),
                a.getActedBy().getName(), a.getActedAt());
    }
}
