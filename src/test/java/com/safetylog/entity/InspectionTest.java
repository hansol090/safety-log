package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 점검 기록 생성 규칙 단위 테스트 (DB 없이)
class InspectionTest {

    // 항목 2개짜리 지게차 일일 점검표
    private final ChecklistTemplate template = ChecklistTemplate.create("지게차 일일", InspectionTarget.EQUIPMENT,
            new EquipmentType("지게차"), InspectionCycle.DAILY, List.of("브레이크", "경음기"));
    // 점검 시각
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 14, 9, 0);

    // 점검 기록 만들기 도우미 (장비·점검자는 규칙 검사에 필요 없어서 null)
    private Inspection inspect(Inspection.AnswerInput... answers) {
        return Inspection.ofEquipment(null, template, null, now, List.of(answers), null);
    }

    // 지정한 에러 코드로 거절되는지 확인
    private void assertRejected(ErrorCode code, Inspection.AnswerInput... answers) {
        assertThatThrownBy(() -> inspect(answers))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(code);
    }

    @Test
    @DisplayName("모두 양호면 PASS, 항목 내용과 기간 키가 기록된다")
    void pass() {
        Inspection inspection = inspect(new Inspection.AnswerInput(2, true, null, null),
                new Inspection.AnswerInput(1, true, " ", null));
        assertThat(inspection.getResult()).isEqualTo(InspectionResult.PASS);
        assertThat(inspection.getPeriodKey()).isEqualTo("2026-12-14");
        // 입력 순서와 관계없이 점검표 순서대로, 내용은 점검표에서 복사
        assertThat(inspection.getAnswers()).extracting(InspectionAnswer::getContent).containsExactly("브레이크", "경음기");
        // 공백만 있는 사유는 없는 것으로
        assertThat(inspection.getAnswers().get(0).getNote()).isNull();
    }

    @Test
    @DisplayName("불량이 하나라도 있으면 FAIL")
    void fail() {
        Inspection inspection = inspect(new Inspection.AnswerInput(1, false, "브레이크 밀림", null),
                new Inspection.AnswerInput(2, true, null, null));
        assertThat(inspection.getResult()).isEqualTo(InspectionResult.FAIL);
    }

    @Test
    @DisplayName("불량인데 사유가 없으면 거절")
    void failNeedsNote() {
        assertRejected(ErrorCode.FAIL_NOTE_REQUIRED, new Inspection.AnswerInput(1, false, "  ", null),
                new Inspection.AnswerInput(2, true, null, null));
    }

    @Test
    @DisplayName("빠진 항목, 없는 항목, 같은 항목 두 번은 모두 거절")
    void answersMustMatchItems() {
        // 빠진 항목
        assertRejected(ErrorCode.INVALID_ANSWERS, new Inspection.AnswerInput(1, true, null, null));
        // 없는 항목
        assertRejected(ErrorCode.INVALID_ANSWERS, new Inspection.AnswerInput(1, true, null, null),
                new Inspection.AnswerInput(3, true, null, null));
        // 같은 항목 두 번
        assertRejected(ErrorCode.INVALID_ANSWERS, new Inspection.AnswerInput(1, true, null, null),
                new Inspection.AnswerInput(1, true, null, null));
    }
}
