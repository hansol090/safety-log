package com.safetylog.entity;

// 장비 승인 이력에 남는 일의 종류
public enum EquipmentApprovalAction {
    // 협력사가 등록을 신청함
    REQUESTED,
    // 반려된 신청을 고쳐서 다시 신청함
    RESUBMITTED,
    // 원청이 승인함 (QR 발급)
    APPROVED,
    // 원청이 반려함 (사유 필수)
    REJECTED,
    // 원청이 직접 등록함 (승인 절차 없이 바로 반입 대기)
    REGISTERED
}
