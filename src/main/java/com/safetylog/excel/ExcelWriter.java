package com.safetylog.excel;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 표 데이터(머리글 + 행)를 .xlsx 파일 바이트로 바꿈 (DB·JPA를 몰라서 따로 테스트하기 쉬움)
public final class ExcelWriter {

    // 열 너비 상한 (글자 수 기준, 긴 메모 때문에 열이 끝없이 넓어지지 않게)
    private static final int MAX_COLUMN_CHARS = 50;
    // 열 너비 하한
    private static final int MIN_COLUMN_CHARS = 6;

    // 시트 하나: 이름, 머리글, 행 목록 (칸 값은 String·Number·LocalDate·LocalDateTime·null)
    public record Sheet(String name, List<String> headers, List<List<Object>> rows) {
    }

    // 객체로 만들 일이 없는 도구 클래스
    private ExcelWriter() {
    }

    // 시트 목록을 엑셀 파일로 만들어 바이트로 돌려줌
    public static byte[] write(List<Sheet> sheets) {
        // 다 쓰면 통합문서를 닫아 메모리를 돌려줌
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // 칸 서식은 통합문서마다 개수 제한이 있어 한 번만 만들어 재사용
            Styles styles = new Styles(workbook);
            for (Sheet sheet : sheets) {
                writeSheet(workbook, styles, sheet);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            // 메모리에 쓰는 것이라 실제로는 거의 안 나지만, 체크 예외를 밖으로 넘기지 않게 감쌈
            throw new UncheckedIOException(e);
        }
    }

    // 시트 하나 쓰기
    private static void writeSheet(Workbook workbook, Styles styles, Sheet data) {
        // 시트 이름에 쓸 수 없는 문자(: / ? * [ ])와 31자 초과를 안전하게 정리
        org.apache.poi.ss.usermodel.Sheet sheet = workbook.createSheet(WorkbookUtil.createSafeSheetName(data.name()));
        int columns = data.headers().size();
        // 열마다 가장 긴 글자 폭 (너비 계산용)
        int[] widths = new int[columns];

        // 0번째 줄: 머리글
        Row header = sheet.createRow(0);
        for (int c = 0; c < columns; c++) {
            Cell cell = header.createCell(c);
            cell.setCellValue(data.headers().get(c));
            cell.setCellStyle(styles.header);
            widths[c] = displayWidth(data.headers().get(c));
        }

        // 1번째 줄부터: 데이터
        for (int r = 0; r < data.rows().size(); r++) {
            Row row = sheet.createRow(r + 1);
            List<Object> values = data.rows().get(r);
            for (int c = 0; c < columns; c++) {
                Object value = c < values.size() ? values.get(c) : null;
                // 빈 값은 칸을 만들지 않음 (엑셀에서 빈칸으로 보임)
                if (value == null) {
                    continue;
                }
                Cell cell = row.createCell(c);
                widths[c] = Math.max(widths[c], setValue(cell, value, styles));
            }
        }

        // 머리글 줄 고정 (아래로 내려도 머리글이 보이게)
        sheet.createFreezePane(0, 1);
        // 머리글에 필터 버튼 (회사·결과별로 골라 보기)
        if (columns > 0) {
            sheet.setAutoFilter(new CellRangeAddress(0, Math.max(0, data.rows().size()), 0, columns - 1));
        }
        // 열 너비: 글자 폭 + 여유 2칸 (엑셀 단위는 글자 1개 = 256)
        for (int c = 0; c < columns; c++) {
            int chars = Math.min(MAX_COLUMN_CHARS, Math.max(MIN_COLUMN_CHARS, widths[c] + 2));
            sheet.setColumnWidth(c, chars * 256);
        }
    }

    // 값 종류에 맞게 칸에 넣고, 화면에 보이는 글자 폭을 돌려줌
    private static int setValue(Cell cell, Object value, Styles styles) {
        if (value instanceof Number number) {
            // 숫자는 숫자로 넣어야 엑셀에서 합계·정렬이 됨
            cell.setCellValue(number.doubleValue());
            return String.valueOf(value).length();
        }
        if (value instanceof LocalDateTime dateTime) {
            // 날짜는 날짜 서식으로 넣어야 엑셀에서 날짜 정렬·필터가 됨
            cell.setCellValue(dateTime);
            cell.setCellStyle(styles.dateTime);
            return 16;
        }
        if (value instanceof LocalDate date) {
            cell.setCellValue(date);
            cell.setCellStyle(styles.date);
            return 10;
        }
        // 나머지는 글자로 (글자 칸은 '='로 시작해도 수식으로 계산되지 않음)
        String text = value.toString();
        cell.setCellValue(text);
        // 줄바꿈이 있으면 줄바꿈 서식
        if (text.contains("\n")) {
            cell.setCellStyle(styles.wrap);
        }
        return displayWidth(text);
    }

    // 화면에 보이는 글자 폭 (한글 등 넓은 글자는 2칸, 여러 줄이면 가장 긴 줄)
    static int displayWidth(String text) {
        int max = 0;
        for (String line : text.split("\n")) {
            int width = 0;
            for (int i = 0; i < line.length(); i++) {
                width += line.charAt(i) > 0x2E80 ? 2 : 1;
            }
            max = Math.max(max, width);
        }
        return max;
    }

    // 통합문서에서 같이 쓰는 칸 서식 모음
    private static final class Styles {
        // 머리글: 굵게, 회색 배경, 가운데 정렬
        private final CellStyle header;
        // 날짜: 2026-12-24
        private final CellStyle date;
        // 날짜·시각: 2026-12-24 09:30
        private final CellStyle dateTime;
        // 여러 줄 글자
        private final CellStyle wrap;

        private Styles(Workbook workbook) {
            Font bold = workbook.createFont();
            bold.setBold(true);
            header = workbook.createCellStyle();
            header.setFont(bold);
            header.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setAlignment(HorizontalAlignment.CENTER);

            // 엑셀 날짜 서식 번호는 통합문서가 관리
            short dateFormat = workbook.createDataFormat().getFormat("yyyy-mm-dd");
            short dateTimeFormat = workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm");
            date = workbook.createCellStyle();
            date.setDataFormat(dateFormat);
            dateTime = workbook.createCellStyle();
            dateTime.setDataFormat(dateTimeFormat);

            wrap = workbook.createCellStyle();
            wrap.setWrapText(true);
        }
    }
}
