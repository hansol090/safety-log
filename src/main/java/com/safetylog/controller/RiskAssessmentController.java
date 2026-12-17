package com.safetylog.controller;

import com.safetylog.dto.RiskAssessmentRequest;
import com.safetylog.dto.RiskAssessmentResponse;
import com.safetylog.security.LoginUser;
import com.safetylog.service.RiskAssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 위험성평가 API (작성은 원청, 조회는 누구나)
@Tag(name = "위험성평가", description = "빈도×강도 평가와 감소 대책")
@RestController
@RequestMapping("/api/risk-assessments")
public class RiskAssessmentController {

    // 위험성평가 서비스
    private final RiskAssessmentService assessmentService;

    public RiskAssessmentController(RiskAssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @Operation(summary = "위험성평가 작성",
            description = "원청(관리자·점검자)만. 위험성 '보통' 이상은 감소 대책과 대책 후 빈도·강도가 필요하고, 대책 후 점수는 원래보다 낮아야 합니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
    public RiskAssessmentResponse create(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                         @Valid @RequestBody RiskAssessmentRequest request) {
        return assessmentService.create(loginUser, request);
    }

    @Operation(summary = "위험성평가 목록", description = "최신순, 등급별 항목 수 포함")
    @GetMapping
    public List<RiskAssessmentResponse> search(@RequestParam(name = "siteId", required = false) Long siteId) {
        return assessmentService.search(siteId);
    }

    @Operation(summary = "위험성평가 상세", description = "항목별 점수·등급·대책 포함")
    @GetMapping("/{id}")
    public RiskAssessmentResponse get(@PathVariable("id") Long id) {
        return assessmentService.get(id);
    }
}
