package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 위험성평가 규칙 단위 테스트 (점수·등급 계산, 감소 대책 규칙)
class RiskAssessmentTest {

    // 평가 시각
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 17, 9, 0);

    // 항목 입력 만들기 도우미
    private RiskItem.Input item(int f, int s, String measure, Integer rf, Integer rs) {
        return new RiskItem.Input("지게차 상하차", "후진 중 보행자 충돌", f, s, measure, rf, rs);
    }

    // 평가 만들기 도우미 (사업장·평가자는 규칙 검사에 필요 없어서 null)
    private RiskAssessment create(RiskItem.Input... inputs) {
        return RiskAssessment.create(null, null, "조립 1라인 정기 평가", null, null, true, now, List.of(inputs));
    }

    // 지정한 에러 코드로 거절되는지
    private void assertRejected(ErrorCode code, RiskItem.Input input) {
        assertThatThrownBy(() -> create(input))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(code);
    }

    @Test
    @DisplayName("점수는 빈도×강도, 등급은 1~3 낮음 / 4~6 보통 / 8~12 높음 / 15~20 매우 높음")
    void scoreAndLevel() {
        assertThat(RiskLevel.of(3)).isEqualTo(RiskLevel.LOW);
        assertThat(RiskLevel.of(4)).isEqualTo(RiskLevel.MEDIUM);
        assertThat(RiskLevel.of(6)).isEqualTo(RiskLevel.MEDIUM);
        assertThat(RiskLevel.of(8)).isEqualTo(RiskLevel.HIGH);
        assertThat(RiskLevel.of(12)).isEqualTo(RiskLevel.HIGH);
        assertThat(RiskLevel.of(15)).isEqualTo(RiskLevel.VERY_HIGH);

        RiskAssessment assessment = create(item(1, 2, null, null, null), item(3, 3, "유도자 배치", 1, 3),
                item(5, 4, "보행 통로 분리", 2, 4));
        assertThat(assessment.getItems()).extracting(RiskItem::getScore).containsExactly(2, 9, 20);
        assertThat(assessment.getItems()).extracting(RiskItem::getSeq).containsExactly(1, 2, 3);
        assertThat(assessment.getItems().get(1).getResidualScore()).isEqualTo(3);
        assertThat(assessment.countByLevel(RiskLevel.HIGH)).isEqualTo(1);
        assertThat(assessment.countByLevel(RiskLevel.VERY_HIGH)).isEqualTo(1);
        assertThat(assessment.getAssessedOn()).isEqualTo(now.toLocalDate());
    }

    @Test
    @DisplayName("보통 이상인데 감소 대책이 없으면 거절")
    void mediumNeedsMeasure() {
        assertRejected(ErrorCode.RISK_MEASURE_REQUIRED, item(2, 2, " ", null, null));
    }

    @Test
    @DisplayName("대책이 있으면 대책 후 빈도·강도가 있어야 하고, 원래 점수보다 낮아야 한다")
    void residualMustBeLower() {
        // 대책 후 값 없음
        assertRejected(ErrorCode.INVALID_RESIDUAL_RISK, item(3, 3, "유도자 배치", null, null));
        // 대책 후 점수가 같음 (9 → 9)
        assertRejected(ErrorCode.INVALID_RESIDUAL_RISK, item(3, 3, "유도자 배치", 3, 3));
    }

    @Test
    @DisplayName("빈도는 1~5, 강도는 1~4를 벗어나면 거절 (대책 후 값도 같은 범위)")
    void scaleRange() {
        assertRejected(ErrorCode.INVALID_RISK_SCALE, item(6, 1, null, null, null));
        assertRejected(ErrorCode.INVALID_RISK_SCALE, item(1, 5, null, null, null));
        assertRejected(ErrorCode.INVALID_RISK_SCALE, item(3, 3, "유도자 배치", 0, 3));
    }

    @Test
    @DisplayName("낮음 항목은 대책 없이 저장되고, 대책을 적으면 대책 후 값도 함께 저장된다")
    void lowItem() {
        RiskAssessment assessment = create(item(1, 3, null, null, null), item(1, 2, "안전화 착용 확인", 1, 1));
        assertThat(assessment.getItems().get(0).getMeasure()).isNull();
        assertThat(assessment.getItems().get(1).getResidualScore()).isEqualTo(1);
    }
}
