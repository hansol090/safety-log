package com.safetylog.controller;

import com.safetylog.dto.NotificationResponse;
import com.safetylog.security.LoginUser;
import com.safetylog.service.MissedInspectionService;
import com.safetylog.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// 알림 API (내 알림만 보이고, 미점검 알림을 지금 바로 만드는 것은 관리자만)
@Tag(name = "알림", description = "미점검 알림 확인·읽음 처리")
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    // 알림 조회 서비스
    private final NotificationService notificationService;
    // 미점검 알림 생성 서비스
    private final MissedInspectionService missedInspectionService;

    public NotificationController(NotificationService notificationService,
                                  MissedInspectionService missedInspectionService) {
        this.notificationService = notificationService;
        this.missedInspectionService = missedInspectionService;
    }

    @Operation(summary = "내 알림", description = "최근 50개와 안 읽은 수")
    @GetMapping
    public NotificationResponse.ListResponse list(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser) {
        return notificationService.list(loginUser);
    }

    @Operation(summary = "알림 읽음", description = "다른 사람 알림이면 404")
    @PatchMapping("/{id}/read")
    public NotificationResponse read(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                     @PathVariable("id") Long id) {
        return notificationService.read(loginUser, id);
    }

    @Operation(summary = "모두 읽음")
    @PatchMapping("/read-all")
    public Map<String, Integer> readAll(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser) {
        return Map.of("updated", notificationService.readAll(loginUser));
    }

    @Operation(summary = "미점검 알림 지금 만들기", description = "관리자 전용. 예약 작업(매일 16시)을 기다리지 않고 바로 실행합니다. 이미 보낸 알림은 다시 만들지 않습니다.")
    @PostMapping("/missed-inspections/run")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Integer> runMissed() {
        return Map.of("created", missedInspectionService.notifyDailyMissed());
    }
}
