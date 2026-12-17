package com.safetylog.controller;

import com.safetylog.dto.TbmAttendeeRequest;
import com.safetylog.dto.TbmRequest;
import com.safetylog.dto.TbmResponse;
import com.safetylog.security.LoginUser;
import com.safetylog.service.TbmService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

// TBM 일지 API (작성은 누구나, 협력사는 자기 회사 TBM만 조회)
@Tag(name = "TBM", description = "작업 전 안전점검 회의 일지")
@RestController
@RequestMapping("/api/tbm")
public class TbmController {

    // TBM 서비스
    private final TbmService tbmService;

    public TbmController(TbmService tbmService) {
        this.tbmService = tbmService;
    }

    @Operation(summary = "TBM 작성", description = "작업일은 서버 기준 오늘로 정해집니다. 참석자 1명 이상, 사진은 본인이 올린 것만.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TbmResponse write(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                             @Valid @RequestBody TbmRequest request) {
        return tbmService.write(loginUser, request);
    }

    @Operation(summary = "TBM 목록", description = "기간을 안 주면 오늘, 최대 31일. 협력사는 자기 회사 TBM만 보입니다.")
    @GetMapping
    public List<TbmResponse> search(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                    @RequestParam(name = "siteId", required = false) Long siteId,
                                    @RequestParam(name = "from", required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(name = "to", required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return tbmService.search(loginUser, siteId, from, to);
    }

    @Operation(summary = "TBM 상세", description = "참석자 명단 포함")
    @GetMapping("/{id}")
    public TbmResponse get(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                           @PathVariable("id") Long id) {
        return tbmService.get(loginUser, id);
    }

    @Operation(summary = "늦은 참석자 추가", description = "작성자 본인만, 작업 당일만 가능합니다. 지난 TBM은 409.")
    @PostMapping("/{id}/attendees")
    public TbmResponse addAttendees(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                    @PathVariable("id") Long id,
                                    @Valid @RequestBody TbmAttendeeRequest request) {
        return tbmService.addAttendees(loginUser, id, request);
    }
}
