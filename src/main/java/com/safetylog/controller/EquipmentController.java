package com.safetylog.controller;

import com.safetylog.dto.EquipmentRequest;
import com.safetylog.dto.EquipmentResponse;
import com.safetylog.dto.EquipmentTypeResponse;
import com.safetylog.dto.NameRequest;
import com.safetylog.entity.EquipmentStatus;
import com.safetylog.security.LoginUser;
import com.safetylog.service.EquipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 장비 종류·장비 대장 API
@Tag(name = "장비", description = "장비 종류와 장비 대장 (협력사는 자기 회사 장비만 조회)")
@RestController
@RequestMapping("/api")
public class EquipmentController {

    // 장비 서비스
    private final EquipmentService equipmentService;

    public EquipmentController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @Operation(summary = "장비 종류 등록", description = "관리자 전용. 이름이 겹치면 409.")
    @PostMapping("/equipment-types")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public EquipmentTypeResponse createType(@Valid @RequestBody NameRequest request) {
        return equipmentService.createType(request);
    }

    @Operation(summary = "장비 종류 목록")
    @GetMapping("/equipment-types")
    public List<EquipmentTypeResponse> listTypes() {
        return equipmentService.listTypes();
    }

    @Operation(summary = "장비 등록", description = "관리자 전용. 반입 대기(PENDING_ENTRY) 상태로 등록되고, 관리번호가 겹치면 409.")
    @PostMapping("/equipment")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public EquipmentResponse register(@Valid @RequestBody EquipmentRequest request) {
        return equipmentService.register(request);
    }

    @Operation(summary = "장비 목록", description = "사업장·상태·종류로 거를 수 있고, 협력사 담당자는 자기 회사 장비만 보입니다.")
    @GetMapping("/equipment")
    public List<EquipmentResponse> search(
            @Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
            @RequestParam(name = "siteId", required = false) Long siteId,
            @RequestParam(name = "status", required = false) EquipmentStatus status,
            @RequestParam(name = "typeId", required = false) Long typeId) {
        return equipmentService.search(loginUser, siteId, status, typeId);
    }

    @Operation(summary = "장비 상세", description = "협력사 담당자가 다른 회사 장비를 조회하면 404.")
    @GetMapping("/equipment/{id}")
    public EquipmentResponse get(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                 @PathVariable("id") Long id) {
        return equipmentService.get(loginUser, id);
    }

    @Operation(summary = "장비 반출", description = "관리자 전용. 이미 반출된 장비면 409.")
    @PostMapping("/equipment/{id}/remove")
    @PreAuthorize("hasRole('ADMIN')")
    public EquipmentResponse remove(@PathVariable("id") Long id) {
        return equipmentService.remove(id);
    }
}
