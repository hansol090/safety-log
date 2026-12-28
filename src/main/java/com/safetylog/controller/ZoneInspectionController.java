package com.safetylog.controller;

import com.safetylog.dto.InspectionRequest;
import com.safetylog.dto.InspectionResponse;
import com.safetylog.dto.ZoneInspectionFormResponse;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.security.LoginUser;
import com.safetylog.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 구역 점검 API (구역은 원청 사업장의 일이라 관리자·점검자만, 협력사는 403)
@Tag(name = "구역 점검", description = "작업장·창고 같은 구역의 일일·주간·월간 점검")
@RestController
@RequestMapping("/api/zones")
@PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
public class ZoneInspectionController {

    // 점검 서비스 (장비 점검과 같은 규칙을 씀)
    private final InspectionService inspectionService;

    public ZoneInspectionController(InspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @Operation(summary = "구역 점검 화면 정보", description = "주기에 맞는 사용 중 구역 점검표와, 이번 기간에 이미 점검했는지 알려 줍니다.")
    @GetMapping("/{id}/inspection-form")
    public ZoneInspectionFormResponse form(@PathVariable("id") Long id, @RequestParam("cycle") InspectionCycle cycle) {
        return inspectionService.getZoneForm(id, cycle);
    }

    @Operation(summary = "구역 점검 결과 저장",
            description = "모든 항목에 한 번씩 답해야 하고 불량은 사유가 필요합니다. 같은 기간에 다시 저장하면 409. 구역 불량은 조치 요청을 자동으로 만들지 않습니다.")
    @PostMapping("/{id}/inspections")
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse inspect(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") Long id,
                                      @Valid @RequestBody InspectionRequest request) {
        return inspectionService.inspectZone(loginUser, id, request);
    }

    @Operation(summary = "구역 점검 이력", description = "최신순, 항목 제외")
    @GetMapping("/{id}/inspections")
    public List<InspectionResponse> history(@PathVariable("id") Long id) {
        return inspectionService.zoneHistory(id);
    }
}
