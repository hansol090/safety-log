package com.safetylog.entity;

// 장비 상태와 바뀔 수 있는 방향
// 협력사 신청 → 승인 대기 ──(원청 승인)──> 반입 대기      승인 대기 ──(원청 반려)──> 반려 ──(협력사 수정·재신청)──> 승인 대기
// 반입 대기 ──(반입 점검 적합)──> 사용 가능 ──(점검 부적합)──> 사용 중지 ──(조치 완료)──> 사용 가능
//      └────────────(반입 점검 부적합)──────────────────────────┘          어느 상태에서든 → 반출(끝)
public enum EquipmentStatus {
    // 승인 대기: 협력사가 등록을 신청했고 원청이 아직 검토 전 (QR 없음, 사용 불가)
    APPROVAL_PENDING,
    // 반려: 원청이 신청을 돌려보냄 (협력사가 고쳐서 다시 신청할 수 있음)
    REJECTED,
    // 반입 대기: 승인됐거나 원청이 직접 등록했고 반입 점검 전 (사용 불가)
    PENDING_ENTRY,
    // 사용 가능: 반입 점검을 통과함
    AVAILABLE,
    // 사용 중지: 점검에서 부적합이 나옴 (조치가 끝나야 다시 사용 가능)
    SUSPENDED,
    // 반출: 사업장에서 나감 (더 이상 바뀌지 않음)
    REMOVED;

    // 지금 상태에서 next 상태로 바꿀 수 있는지
    public boolean canChangeTo(EquipmentStatus next) {
        return switch (this) {
            // 승인 대기 → 승인되면 반입 대기, 반려되면 반려, 신청을 거둘 수도 있음(반출)
            case APPROVAL_PENDING -> next == PENDING_ENTRY || next == REJECTED || next == REMOVED;
            // 반려 → 고쳐서 재신청하면 승인 대기, 그만두면 반출
            case REJECTED -> next == APPROVAL_PENDING || next == REMOVED;
            // 반입 대기 → 반입 점검 결과에 따라 사용 가능 또는 사용 중지, 점검 없이 돌려보낼 수도 있음
            case PENDING_ENTRY -> next == AVAILABLE || next == SUSPENDED || next == REMOVED;
            // 사용 가능 → 부적합이면 사용 중지, 또는 반출
            case AVAILABLE -> next == SUSPENDED || next == REMOVED;
            // 사용 중지 → 조치가 끝나면 사용 가능, 또는 반출
            case SUSPENDED -> next == AVAILABLE || next == REMOVED;
            // 반출된 장비는 끝 (다시 쓰려면 새로 반입 등록)
            case REMOVED -> false;
        };
    }

    // 원청 승인을 거친 상태인지 (승인 전·반려면 QR 발급과 점검이 안 됨)
    public boolean isApproved() {
        return this != APPROVAL_PENDING && this != REJECTED;
    }
}
