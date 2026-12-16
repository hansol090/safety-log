package com.safetylog.controller;

import com.safetylog.dto.ActionCommentRequest;
import com.safetylog.dto.ActionCompleteRequest;
import com.safetylog.dto.ActionResponse;
import com.safetylog.entity.ActionStatus;
import com.safetylog.security.LoginUser;
import com.safetylog.service.ActionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 부적합 조치 API (요청 → 조치중 → 조치완료 → 확인완료, 반려는 조치완료 → 조치중)
@Tag(name = "조치", description = "점검 불량 항목의 조치 요청·처리·확인")
@RestController
@RequestMapping("/api/actions")
public class ActionController {

    // 조치 서비스
    private final ActionService actionService;

    public ActionController(ActionService actionService) {
        this.actionService = actionService;
    }

    @Operation(summary = "조치 목록", description = "기한이 가까운 순. 협력사 담당자는 자기 회사에 배정된 조치만 보입니다.")
    @GetMapping
    public List<ActionResponse> search(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                       @RequestParam(name = "status", required = false) ActionStatus status,
                                       @RequestParam(name = "equipmentId", required = false) Long equipmentId) {
        return actionService.search(loginUser, status, equipmentId);
    }

    @Operation(summary = "조치 상세", description = "불량 내용, 조치 내용, 상태 변경 이력 포함")
    @GetMapping("/{id}")
    public ActionResponse get(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                              @PathVariable("id") Long id) {
        return actionService.get(loginUser, id);
    }

    @Operation(summary = "착수", description = "담당 회사 또는 관리자. 요청 상태에서만 가능.")
    @PostMapping("/{id}/start")
    public ActionResponse start(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                @PathVariable("id") Long id) {
        return actionService.start(loginUser, id);
    }

    @Operation(summary = "조치완료", description = "담당 회사 또는 관리자. 조치 내용 필수, 사진 선택.")
    @PostMapping("/{id}/complete")
    public ActionResponse complete(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                   @PathVariable("id") Long id,
                                   @Valid @RequestBody ActionCompleteRequest request) {
        return actionService.complete(loginUser, id, request);
    }

    @Operation(summary = "확인완료", description = "원청만. 장비의 조치가 모두 확인되면 장비가 다시 사용 가능해집니다.")
    @PostMapping("/{id}/verify")
    public ActionResponse verify(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                 @PathVariable("id") Long id,
                                 @Valid @RequestBody(required = false) ActionCommentRequest request) {
        return actionService.verify(loginUser, id, request);
    }

    @Operation(summary = "반려", description = "원청만. 사유 필수, 조치중으로 되돌립니다.")
    @PostMapping("/{id}/reject")
    public ActionResponse reject(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                 @PathVariable("id") Long id,
                                 @Valid @RequestBody(required = false) ActionCommentRequest request) {
        return actionService.reject(loginUser, id, request);
    }
}
