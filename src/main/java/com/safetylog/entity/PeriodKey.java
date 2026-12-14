package com.safetylog.entity;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.IsoFields;

// 점검 기간 키 만들기: 같은 기간에 점검이 두 번 저장되지 않게 하는 기준
public final class PeriodKey {

    // 인스턴스를 만들지 않는 도우미 클래스
    private PeriodKey() {
    }

    // 주기와 날짜로 기간 키 계산
    public static String of(InspectionCycle cycle, LocalDate date) {
        return switch (cycle) {
            // 반입·일일 점검: 날짜 (예: 2026-12-14)
            case ENTRY, DAILY -> date.toString();
            // 주간 점검: ISO 주차 (예: 2026-W51, 월요일 시작, 연말·연초는 그 주가 속한 해 기준)
            case WEEKLY -> String.format("%d-W%02d",
                    date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
            // 월간 점검: 연-월 (예: 2026-12)
            case MONTHLY -> YearMonth.from(date).toString();
        };
    }
}
