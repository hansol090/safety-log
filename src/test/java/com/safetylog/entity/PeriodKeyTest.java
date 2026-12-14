package com.safetylog.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

// 점검 기간 키 계산 단위 테스트
class PeriodKeyTest {

    @Test
    @DisplayName("반입·일일 점검은 날짜, 월간 점검은 연-월")
    void dailyAndMonthly() {
        LocalDate date = LocalDate.of(2026, 12, 14);
        assertThat(PeriodKey.of(InspectionCycle.ENTRY, date)).isEqualTo("2026-12-14");
        assertThat(PeriodKey.of(InspectionCycle.DAILY, date)).isEqualTo("2026-12-14");
        assertThat(PeriodKey.of(InspectionCycle.MONTHLY, date)).isEqualTo("2026-12");
    }

    @Test
    @DisplayName("주간 점검은 ISO 주차, 같은 주의 월요일과 일요일은 같은 키")
    void weekly() {
        // 2026-12-14(월) ~ 2026-12-20(일)은 51주차
        assertThat(PeriodKey.of(InspectionCycle.WEEKLY, LocalDate.of(2026, 12, 14))).isEqualTo("2026-W51");
        assertThat(PeriodKey.of(InspectionCycle.WEEKLY, LocalDate.of(2026, 12, 20))).isEqualTo("2026-W51");
        // 다음 날 월요일은 52주차
        assertThat(PeriodKey.of(InspectionCycle.WEEKLY, LocalDate.of(2026, 12, 21))).isEqualTo("2026-W52");
    }

    @Test
    @DisplayName("연말·연초는 그 주가 속한 해 기준 (달력 연도와 다를 수 있음)")
    void weeklyAcrossYearEnd() {
        // 2027-01-01(금)은 2026년의 53주차에 속함
        assertThat(PeriodKey.of(InspectionCycle.WEEKLY, LocalDate.of(2027, 1, 1))).isEqualTo("2026-W53");
        // 2024-12-30(월)은 2025년 1주차
        assertThat(PeriodKey.of(InspectionCycle.WEEKLY, LocalDate.of(2024, 12, 30))).isEqualTo("2025-W01");
    }
}
