package com.safetylog.controller;

import com.safetylog.entity.ActionStatus;
import com.safetylog.excel.ExportFile;
import com.safetylog.security.LoginUser;
import com.safetylog.service.ExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

// 엑셀 내려받기 API
@Tag(name = "엑셀", description = "점검 기록·조치 현황 엑셀 파일 내려받기")
@RestController
@RequestMapping("/api/exports")
public class ExportController {

    // 엑셀 파일 종류 (.xlsx)
    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    // 엑셀 서비스
    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    @Operation(summary = "점검 기록 엑셀",
            description = "기간(최대 92일, 기본은 이번 달 1일~오늘)의 점검 기록과 불량 항목. 협력사는 자기 회사 장비만.")
    @GetMapping("/inspections")
    public ResponseEntity<byte[]> inspections(
            @Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(name = "siteId", required = false) Long siteId,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return download(exportService.inspections(loginUser, siteId, from, to));
    }

    @Operation(summary = "조치 현황 엑셀", description = "조치 요청 목록과 기한 지난 일수. 협력사는 자기 회사 담당만.")
    @GetMapping("/actions")
    public ResponseEntity<byte[]> actions(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                          @RequestParam(name = "siteId", required = false) Long siteId,
                                          @RequestParam(name = "status", required = false) ActionStatus status) {
        return download(exportService.actions(loginUser, siteId, status));
    }

    // 파일로 내려주는 응답 (성공할 때만 엑셀 형식, 에러는 평소처럼 JSON)
    private static ResponseEntity<byte[]> download(ExportFile file) {
        // 한글 파일 이름이 깨지지 않게 UTF-8로 인코딩한 이름(filename*)을 붙임
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.content());
    }
}
