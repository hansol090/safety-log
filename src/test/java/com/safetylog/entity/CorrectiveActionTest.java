package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 조치 상태 규칙 단위 테스트 (DB 없이)
class CorrectiveActionTest {

    // 요청 시각과 기한 (기한은 12월 17일)
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 14, 9, 0);
    private final LocalDate due = LocalDate.of(2026, 12, 17);

    // 요청 상태의 조치 (불량 항목·처리자는 규칙 검사에 필요 없어서 null)
    private CorrectiveAction newAction() {
        Company partner = new Company("가상 장비임대", CompanyType.CONTRACTOR);
        Equipment equipment = new Equipment(null, null, "FL-001", null, partner, null);
        return CorrectiveAction.request(null, equipment, due, now);
    }

    // 지정한 에러 코드로 거절되는지
    private void assertRejected(ErrorCode code, Executable call) {
        assertThatThrownBy(call::execute)
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(code);
    }

    @Test
    @DisplayName("요청 → 조치중 → 조치완료 → 확인완료, 단계마다 이력이 한 줄씩 나온다")
    void normalFlow() {
        CorrectiveAction action = newAction();
        ActionHistory started = action.start(null, now);
        assertThat(started.getFromStatus()).isEqualTo(ActionStatus.REQUESTED);
        assertThat(started.getToStatus()).isEqualTo(ActionStatus.IN_PROGRESS);
        action.complete("브레이크 패드 교체", null, null, now);
        assertThat(action.getActionNote()).isEqualTo("브레이크 패드 교체");
        ActionHistory verified = action.verify(" ", null, now);
        assertThat(verified.getComment()).isNull();
        assertThat(action.getStatus()).isEqualTo(ActionStatus.VERIFIED);
    }

    @Test
    @DisplayName("단계를 건너뛰거나 확인완료 뒤에 바꿀 수 없다")
    void cannotSkip() {
        CorrectiveAction action = newAction();
        // 요청에서 바로 조치완료·확인완료 불가
        assertRejected(ErrorCode.INVALID_STATUS_CHANGE, () -> action.complete("조치", null, null, now));
        assertRejected(ErrorCode.INVALID_STATUS_CHANGE, () -> action.verify(null, null, now));
        // 순서대로 끝낸 뒤에는 착수도 반려도 불가
        action.start(null, now);
        action.complete("조치", null, null, now);
        action.verify(null, null, now);
        assertRejected(ErrorCode.INVALID_STATUS_CHANGE, () -> action.start(null, now));
        assertRejected(ErrorCode.INVALID_STATUS_CHANGE, () -> action.reject("다시", null, now));
    }

    @Test
    @DisplayName("반려는 조치완료에서만, 사유가 있어야 하고, 착수로는 되돌릴 수 없다")
    void reject() {
        CorrectiveAction action = newAction();
        action.start(null, now);
        // 조치중에서 반려 불가
        assertRejected(ErrorCode.INVALID_STATUS_CHANGE, () -> action.reject("사유", null, now));
        action.complete("조치", null, null, now);
        // 조치완료에서 '착수'로 사유 없이 되돌리기 불가
        assertRejected(ErrorCode.INVALID_STATUS_CHANGE, () -> action.start(null, now));
        // 사유 없는 반려 불가
        assertRejected(ErrorCode.REJECT_REASON_REQUIRED, () -> action.reject(" ", null, now));
        ActionHistory rejected = action.reject("사진이 흐려요", null, now);
        assertThat(rejected.getToStatus()).isEqualTo(ActionStatus.IN_PROGRESS);
        assertThat(rejected.getComment()).isEqualTo("사진이 흐려요");
    }

    @Test
    @DisplayName("조치 내용 없이 조치완료할 수 없고, 상태도 그대로")
    void completeNeedsNote() {
        CorrectiveAction action = newAction();
        action.start(null, now);
        assertRejected(ErrorCode.ACTION_NOTE_REQUIRED, () -> action.complete("  ", null, null, now));
        assertThat(action.getStatus()).isEqualTo(ActionStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("기한 다음 날부터 지연, 확인완료된 조치는 지연이 아니다")
    void overdue() {
        CorrectiveAction action = newAction();
        assertThat(action.isOverdue(due)).isFalse();
        assertThat(action.isOverdue(due.plusDays(1))).isTrue();
        action.start(null, now);
        action.complete("조치", null, null, now);
        action.verify(null, null, now);
        assertThat(action.isOverdue(due.plusDays(1))).isFalse();
    }
}
