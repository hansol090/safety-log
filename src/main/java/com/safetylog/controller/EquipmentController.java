package com.safetylog.controller;

import com.safetylog.dto.EquipmentApplyRequest;
import com.safetylog.dto.EquipmentApprovalResponse;
import com.safetylog.dto.EquipmentRejectRequest;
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

    @Operation(summary = "장비 직접 등록", description = "관리자 전용. 승인 없이 반입 대기(PENDING_ENTRY)로 등록되고, 관리번호가 겹치면 409.")
    @PostMapping("/equipment")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public EquipmentResponse register(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                      @Valid @RequestBody EquipmentRequest request) {
        return equipmentService.register(loginUser, request);
    }

    @Operation(summary = "장비 등록 신청", description = "협력사 전용. 자기 회사 장비로 승인 대기(APPROVAL_PENDING) 상태가 되고, QR은 승인 때 발급.")
    @PostMapping("/equipment/requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CONTRACTOR')")
    public EquipmentResponse apply(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                   @Valid @RequestBody EquipmentApplyRequest request) {
        return equipmentService.apply(loginUser, request);
    }

    @Operation(summary = "반려된 신청 고쳐서 재신청", description = "협력사 전용, 자기 회사 장비만. 반려 상태가 아니면 409.")
    @PutMapping("/equipment/{id}/request")
    @PreAuthorize("hasRole('CONTRACTOR')")
    public EquipmentResponse resubmit(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") Long id,
                                      @Valid @RequestBody EquipmentApplyRequest request) {
        return equipmentService.resubmit(loginUser, id, request);
    }

    @Operation(summary = "장비 등록 승인", description = "관리자·점검자. 반입 대기로 바뀌고 QR이 발급됨. 승인 대기가 아니면 409.")
    @PostMapping("/equipment/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
    public EquipmentResponse approve(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                     @PathVariable("id") Long id) {
        return equipmentService.approve(loginUser, id);
    }

    @Operation(summary = "장비 등록 반려", description = "관리자·점검자. 사유 필수(없으면 400), 승인 대기가 아니면 409.")
    @PostMapping("/equipment/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
    public EquipmentResponse reject(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                    @PathVariable("id") Long id,
                                    @Valid @RequestBody EquipmentRejectRequest request) {
        return equipmentService.reject(loginUser, id, request.reason());
    }

    @Operation(summary = "장비 승인 이력", description = "신청·재신청·승인·반려 기록. 협력사는 자기 회사 장비만.")
    @GetMapping("/equipment/{id}/approvals")
    public List<EquipmentApprovalResponse> approvals(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                                     @PathVariable("id") Long id) {
        return equipmentService.approvals(loginUser, id);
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
