package com.safetylog.controller;

import com.safetylog.dto.ActionCommentRequest;
import com.safetylog.dto.RiskAssessmentRequest;
import com.safetylog.dto.RiskAssessmentResponse;
import com.safetylog.entity.RiskStatus;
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

// 위험성평가 API (작성은 누구나·협력사는 원청 승인 필요, 승인·반려는 원청, 승인된 평가는 누구나 조회)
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
            description = "원청이 쓰면 바로 승인(APPROVED), 협력사가 쓰면 승인 대기(SUBMITTED). 위험성 '보통' 이상은 감소 대책과 대책 후 빈도·강도가 필요하고, 대책 후 점수는 원래보다 낮아야 합니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RiskAssessmentResponse create(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                         @Valid @RequestBody RiskAssessmentRequest request) {
        return assessmentService.create(loginUser, request);
    }

    @Operation(summary = "고쳐서 다시 제출", description = "작성 회사만. 승인 대기·반려 상태에서만 되고(승인된 평가는 409), 다시 승인 대기가 됩니다.")
    @PutMapping("/{id}")
    public RiskAssessmentResponse resubmit(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                           @PathVariable("id") Long id,
                                           @Valid @RequestBody RiskAssessmentRequest request) {
        return assessmentService.resubmit(loginUser, id, request);
    }

    @Operation(summary = "위험성평가 승인", description = "원청(관리자·점검자)만. 승인 대기가 아니면 409.")
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
    public RiskAssessmentResponse approve(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                          @PathVariable("id") Long id) {
        return assessmentService.approve(loginUser, id);
    }

    @Operation(summary = "위험성평가 반려", description = "원청(관리자·점검자)만. 의견 필수(없으면 400), 승인 대기가 아니면 409.")
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
    public RiskAssessmentResponse reject(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                         @PathVariable("id") Long id,
                                         @Valid @RequestBody ActionCommentRequest request) {
        return assessmentService.reject(loginUser, id, request.comment());
    }

    @Operation(summary = "위험성평가 목록", description = "최신순, 등급별 항목 수 포함. 협력사는 승인된 평가와 자기 회사 평가만 보입니다.")
    @GetMapping
    public List<RiskAssessmentResponse> search(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                               @RequestParam(name = "siteId", required = false) Long siteId,
                                               @RequestParam(name = "status", required = false) RiskStatus status) {
        return assessmentService.search(loginUser, siteId, status);
    }

    @Operation(summary = "위험성평가 상세", description = "항목별 점수·등급·대책 포함. 협력사가 다른 회사의 승인 전 평가를 열면 404.")
    @GetMapping("/{id}")
    public RiskAssessmentResponse get(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") Long id) {
        return assessmentService.get(loginUser, id);
    }
}
