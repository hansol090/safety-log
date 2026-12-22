package com.safetylog.controller;

import com.safetylog.dto.DashboardResponse;
import com.safetylog.security.LoginUser;
import com.safetylog.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 대시보드 API
@Tag(name = "대시보드", description = "오늘 챙길 일 한눈에 보기")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    // 대시보드 서비스
    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "대시보드",
            description = "일일·주간·월간 점검 진행률과 미점검 장비, 장비·조치 현황, 기한 지난 조치, 오늘 TBM, 높은 위험 평가. 협력사는 자기 회사 숫자만 보입니다.")
    @GetMapping
    public DashboardResponse get(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                 @RequestParam(name = "siteId", required = false) Long siteId) {
        return dashboardService.get(loginUser, siteId);
    }
}
