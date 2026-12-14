package com.safetylog.controller;

import com.safetylog.dto.ChecklistTemplateRequest;
import com.safetylog.dto.ChecklistTemplateResponse;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.entity.InspectionTarget;
import com.safetylog.service.ChecklistTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 점검표 API (조회는 로그인한 모두, 등록·사용 중지는 관리자)
@Tag(name = "점검표", description = "구역·장비 종류별, 반입·일일·주간·월간 점검표")
@RestController
@RequestMapping("/api/checklist-templates")
public class ChecklistTemplateController {

    // 점검표 서비스
    private final ChecklistTemplateService templateService;

    public ChecklistTemplateController(ChecklistTemplateService templateService) {
        this.templateService = templateService;
    }

    @Operation(summary = "점검표 등록",
            description = "관리자 전용. 장비 점검표는 장비 종류가 필요하고, 같은 종류·주기에 사용 중인 점검표가 있으면 409.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ChecklistTemplateResponse create(@Valid @RequestBody ChecklistTemplateRequest request) {
        return templateService.create(request);
    }

    @Operation(summary = "점검표 목록", description = "대상·주기·사용 여부로 거를 수 있습니다.")
    @GetMapping
    public List<ChecklistTemplateResponse> search(
            @RequestParam(name = "target", required = false) InspectionTarget target,
            @RequestParam(name = "cycle", required = false) InspectionCycle cycle,
            @RequestParam(name = "active", required = false) Boolean active) {
        return templateService.search(target, cycle, active);
    }

    @Operation(summary = "점검표 상세", description = "점검 항목까지 포함합니다.")
    @GetMapping("/{id}")
    public ChecklistTemplateResponse get(@PathVariable("id") Long id) {
        return templateService.get(id);
    }

    @Operation(summary = "점검표 사용 중지",
            description = "관리자 전용. 항목을 바꾸려면 이전 점검표를 사용 중지하고 새로 만듭니다. 과거 점검 기록은 그대로 남습니다.")
    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ChecklistTemplateResponse deactivate(@PathVariable("id") Long id) {
        return templateService.deactivate(id);
    }
}
