package com.safetylog.entity;

// 위험성평가 상태
// 협력사 작성 → 승인 대기 ──(원청 승인)──> 승인 (모든 회사에 공유)
//                    └──(원청 반려, 의견 필수)──> 반려 ──(협력사 수정·재제출)──> 승인 대기
// 원청이 작성하면 바로 승인
public enum RiskStatus {
    // 승인 대기: 제출됐고 원청 검토 전 (작성 회사와 원청만 볼 수 있음)
    SUBMITTED,
    // 반려: 원청이 돌려보냄 (작성 회사가 고쳐서 다시 제출)
    REJECTED,
    // 승인: 원청이 확인함 (모든 회사가 볼 수 있고 더 이상 고칠 수 없음)
    APPROVED;

    // 작성 회사가 내용을 고칠 수 있는 상태인지 (승인된 평가는 고칠 수 없음)
    public boolean isEditable() {
        return this != APPROVED;
    }
}
