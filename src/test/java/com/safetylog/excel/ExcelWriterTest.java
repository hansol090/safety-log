package com.safetylog.excel;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 엑셀 만들기 테스트: 값 종류별 칸 형식, 빈 값, 시트 이름 정리
class ExcelWriterTest {

    @Test
    @DisplayName("글자는 글자, 숫자는 숫자, 날짜는 날짜 서식으로 들어가고 null은 빈칸이다")
    void writesValuesByType() throws Exception {
        LocalDateTime at = LocalDateTime.of(2026, 12, 24, 9, 30);
        byte[] bytes = ExcelWriter.write(List.of(new ExcelWriter.Sheet("점검 기록",
                List.of("일시", "관리번호", "불량 수", "기한", "메모"),
                List.of(Arrays.asList(at, "=SUM(A1)", 2, LocalDate.of(2026, 12, 31), null)))));

        // 만든 파일을 다시 열어서 확인
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheet("점검 기록");
            // 머리글
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("관리번호");
            Row row = sheet.getRow(1);
            // 날짜·시각은 날짜 서식이 붙은 숫자 칸
            assertThat(row.getCell(0).getLocalDateTimeCellValue()).isEqualTo(at);
            assertThat(row.getCell(0).getCellStyle().getDataFormatString()).isEqualTo("yyyy-mm-dd hh:mm");
            // '='로 시작하는 글자도 수식이 아니라 글자 칸 (사용자가 적은 메모가 계산되지 않게)
            assertThat(row.getCell(1).getCellType()).isEqualTo(CellType.STRING);
            assertThat(row.getCell(1).getStringCellValue()).isEqualTo("=SUM(A1)");
            // 숫자는 숫자 칸 (엑셀에서 합계 가능)
            assertThat(row.getCell(2).getNumericCellValue()).isEqualTo(2.0);
            assertThat(row.getCell(3).getCellStyle().getDataFormatString()).isEqualTo("yyyy-mm-dd");
            // null은 칸 자체가 없음
            assertThat(row.getCell(4)).isNull();
            // 머리글 줄이 고정되어 있음
            assertThat(sheet.getPaneInformation().isFreezePane()).isTrue();
        }
    }

    @Test
    @DisplayName("시트 이름에 쓸 수 없는 문자는 바뀌고, 한글은 2칸 폭으로 센다")
    void sanitizesSheetNameAndCountsWideChars() throws Exception {
        byte[] bytes = ExcelWriter.write(List.of(new ExcelWriter.Sheet("2026/12 [점검]", List.of("a"), List.of())));
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            // '/', '[', ']'는 시트 이름에 쓸 수 없어 다른 문자로 바뀜
            assertThat(workbook.getSheetAt(0).getSheetName()).doesNotContain("/", "[", "]");
        }
        assertThat(ExcelWriter.displayWidth("FL-001")).isEqualTo(6);
        assertThat(ExcelWriter.displayWidth("지게차")).isEqualTo(6);
        // 여러 줄이면 가장 긴 줄 기준
        assertThat(ExcelWriter.displayWidth("ab\nabcd")).isEqualTo(4);
    }
}
