package com.safetylog.controller;

import com.safetylog.dto.InspectionFormResponse;
import com.safetylog.dto.InspectionRequest;
import com.safetylog.dto.InspectionResponse;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.security.LoginUser;
import com.safetylog.service.InspectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 장비 점검 API (반입 점검은 원청만, 정기 점검은 협력사도 자기 회사 장비에 가능)
@Tag(name = "점검", description = "반입·일일·주간·월간 장비 점검")
@RestController
@RequestMapping("/api")
public class InspectionController {

    // 점검 서비스
    private final InspectionService inspectionService;

    public InspectionController(InspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @Operation(summary = "점검 화면 정보", description = "장비 종류·주기에 맞는 사용 중 점검표와, 이번 기간에 이미 점검했는지 알려 줍니다.")
    @GetMapping("/equipment/{id}/inspection-form")
    public InspectionFormResponse form(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                       @PathVariable("id") Long id,
                                       @RequestParam("cycle") InspectionCycle cycle) {
        return inspectionService.getForm(loginUser, id, cycle);
    }

    @Operation(summary = "점검 결과 저장",
            description = "모든 항목에 한 번씩 답해야 하고 불량은 사유가 필요합니다. 반입 점검 합격이면 사용 가능, 불량이 있으면 사용 중지로 바뀝니다. 같은 기간에 다시 저장하면 409.")
    @PostMapping("/equipment/{id}/inspections")
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse inspect(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") Long id,
                                      @Valid @RequestBody InspectionRequest request) {
        return inspectionService.inspect(loginUser, id, request);
    }

    @Operation(summary = "장비 점검 이력", description = "최신순, 항목 제외")
    @GetMapping("/equipment/{id}/inspections")
    public List<InspectionResponse> history(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                            @PathVariable("id") Long id) {
        return inspectionService.history(loginUser, id);
    }

    @Operation(summary = "점검 기록 상세", description = "항목별 답과 사진 주소 포함. 협력사가 다른 회사 장비 기록을 보면 404.")
    @GetMapping("/inspections/{id}")
    public InspectionResponse get(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                  @PathVariable("id") Long id) {
        return inspectionService.get(loginUser, id);
    }
}
