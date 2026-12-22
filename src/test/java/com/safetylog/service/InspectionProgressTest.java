package com.safetylog.service;

import com.safetylog.dto.ActiveTemplateKey;
import com.safetylog.dto.DoneInspection;
import com.safetylog.entity.EquipmentStatus;
import com.safetylog.entity.InspectionCycle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// 점검 진행률 계산 단위 테스트 (DB 없이)
class InspectionProgressTest {

    // 장비 종류 ID (1: 지게차, 2: 크레인)
    private static final long FORKLIFT = 1L;
    private static final long CRANE = 2L;

    // 장비 4대: 사용 가능 지게차 2, 사용 중지 지게차 1, 사용 가능 크레인 1
    private final List<InspectionProgress.Target> equipment = List.of(
            target(10L, FORKLIFT, "FL-001", EquipmentStatus.AVAILABLE),
            target(11L, FORKLIFT, "FL-002", EquipmentStatus.AVAILABLE),
            target(12L, FORKLIFT, "FL-003", EquipmentStatus.SUSPENDED),
            target(20L, CRANE, "CR-001", EquipmentStatus.AVAILABLE));

    // 계산용 장비 만들기 도우미
    private static InspectionProgress.Target target(long id, long typeId, String manageNo, EquipmentStatus status) {
        return new InspectionProgress.Target(id, typeId, manageNo, "종류", "가상 장비임대", status);
    }

    @Test
    @DisplayName("대상은 사용 가능 상태이면서 그 종류·주기의 사용 중 점검표가 있는 장비만")
    void targetsAreAvailableWithTemplate() {
        // 지게차만 일일 점검표가 있음, FL-002는 오늘 점검 완료
        var progress = InspectionProgress.of(InspectionCycle.DAILY, "2026-12-22", equipment,
                Set.of(new ActiveTemplateKey(FORKLIFT, InspectionCycle.DAILY)),
                Set.of(new DoneInspection(11L, InspectionCycle.DAILY)));
        assertThat(progress.targetCount()).isEqualTo(2);   // FL-001, FL-002 (사용 중지 FL-003·점검표 없는 크레인 제외)
        assertThat(progress.doneCount()).isEqualTo(1);
        assertThat(progress.missing()).extracting(InspectionProgress.Missing::manageNo).containsExactly("FL-001");
    }

    @Test
    @DisplayName("다른 주기의 완료 기록은 섞이지 않는다 (일일 점검을 했어도 주간은 미점검)")
    void cyclesAreSeparate() {
        var progress = InspectionProgress.of(InspectionCycle.WEEKLY, "2026-W52", equipment,
                Set.of(new ActiveTemplateKey(FORKLIFT, InspectionCycle.WEEKLY)),
                Set.of(new DoneInspection(11L, InspectionCycle.DAILY)));
        assertThat(progress.targetCount()).isEqualTo(2);
        assertThat(progress.doneCount()).isZero();
    }

    @Test
    @DisplayName("점검표가 없는 주기는 대상 0대")
    void noTemplateNoTarget() {
        var progress = InspectionProgress.of(InspectionCycle.MONTHLY, "2026-12", equipment, Set.of(), Set.of());
        assertThat(progress.targetCount()).isZero();
        assertThat(progress.missing()).isEmpty();
    }
}
