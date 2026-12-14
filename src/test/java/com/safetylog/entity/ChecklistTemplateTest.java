package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 점검표 생성 규칙 단위 테스트
class ChecklistTemplateTest {

    // 테스트용 장비 종류
    private final EquipmentType forklift = new EquipmentType("지게차");

    // 규칙 위반으로 INVALID_TEMPLATE이 나는지 확인하는 도우미
    private void assertInvalid(InspectionTarget target, EquipmentType type, InspectionCycle cycle, List<String> items) {
        assertThatThrownBy(() -> ChecklistTemplate.create("점검표", target, type, cycle, items))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_TEMPLATE);
    }

    @Test
    @DisplayName("항목은 입력 순서대로 1번부터 번호가 붙고, 처음에는 사용 중")
    void itemsAreNumbered() {
        ChecklistTemplate t = ChecklistTemplate.create("지게차 일일", InspectionTarget.EQUIPMENT, forklift,
                InspectionCycle.DAILY, List.of("브레이크", "경음기", "포크 균열"));
        assertThat(t.isActive()).isTrue();
        assertThat(t.getItems()).extracting(ChecklistItem::getSeq).containsExactly(1, 2, 3);
        assertThat(t.getItems()).extracting(ChecklistItem::getContent).containsExactly("브레이크", "경음기", "포크 균열");
    }

    @Test
    @DisplayName("장비 점검표에 장비 종류가 없으면 400")
    void equipmentNeedsType() {
        assertInvalid(InspectionTarget.EQUIPMENT, null, InspectionCycle.DAILY, List.of("항목"));
    }

    @Test
    @DisplayName("구역 점검표에 장비 종류가 있으면 400")
    void zoneMustNotHaveType() {
        assertInvalid(InspectionTarget.ZONE, forklift, InspectionCycle.DAILY, List.of("항목"));
    }

    @Test
    @DisplayName("반입 점검은 장비에만 있다 (구역 반입 점검표는 400)")
    void zoneCannotBeEntry() {
        assertInvalid(InspectionTarget.ZONE, null, InspectionCycle.ENTRY, List.of("항목"));
    }

    @Test
    @DisplayName("항목이 없으면 400")
    void needsItems() {
        assertInvalid(InspectionTarget.ZONE, null, InspectionCycle.DAILY, List.of());
    }
}
