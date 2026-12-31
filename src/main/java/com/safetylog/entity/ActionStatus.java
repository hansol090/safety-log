package com.safetylog.entity;

// 조치 상태와 바뀔 수 있는 방향
// 미할당 ──(원청 할당)──> 요청 ──(착수)──> 조치중 ──(조치완료)──> 조치완료 ──(원청 확인)──> 확인완료
//                                          ↑──────(원청 반려)──────┘
public enum ActionStatus {
    // 미할당 (점검 불량으로 생김, 원청이 담당 회사·기한·지시사항을 정해 할당하기 전)
    UNASSIGNED,
    // 요청 (원청이 담당 회사에 할당함)
    REQUESTED,
    // 조치중 (담당 회사가 착수)
    IN_PROGRESS,
    // 조치완료 (담당 회사가 조치 내용 제출, 원청 확인 대기)
    DONE,
    // 확인완료 (원청이 확인, 더 이상 바뀌지 않음)
    VERIFIED;

    // 다음 상태로 바꿀 수 있는지 (순서를 건너뛰거나 거꾸로 갈 수 없음, 반려만 조치완료 → 조치중 허용)
    public boolean canChangeTo(ActionStatus next) {
        return switch (this) {
            case UNASSIGNED -> next == REQUESTED;
            case REQUESTED -> next == IN_PROGRESS;
            case IN_PROGRESS -> next == DONE;
            case DONE -> next == VERIFIED || next == IN_PROGRESS;
            case VERIFIED -> false;
        };
    }
}
