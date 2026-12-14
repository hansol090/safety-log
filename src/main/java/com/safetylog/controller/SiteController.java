package com.safetylog.controller;

import com.safetylog.dto.NameRequest;
import com.safetylog.dto.SiteRequest;
import com.safetylog.dto.SiteResponse;
import com.safetylog.dto.ZoneResponse;
import com.safetylog.security.LoginUser;
import com.safetylog.service.SiteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 사업장·구역 API (조회는 로그인한 모두, 등록은 관리자)
@Tag(name = "사업장", description = "사업장과 구역")
@RestController
@RequestMapping("/api/sites")
public class SiteController {

    // 사업장·구역 서비스
    private final SiteService siteService;

    public SiteController(SiteService siteService) {
        this.siteService = siteService;
    }

    @Operation(summary = "사업장 등록", description = "관리자 전용. 등록한 관리자의 회사가 운영 회사가 됩니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public SiteResponse createSite(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                                   @Valid @RequestBody SiteRequest request) {
        return siteService.createSite(loginUser, request);
    }

    @Operation(summary = "사업장 목록")
    @GetMapping
    public List<SiteResponse> listSites() {
        return siteService.listSites();
    }

    @Operation(summary = "구역 등록", description = "관리자 전용. 같은 사업장에 같은 이름이 있으면 409.")
    @PostMapping("/{siteId}/zones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ZoneResponse createZone(@PathVariable("siteId") Long siteId, @Valid @RequestBody NameRequest request) {
        return siteService.createZone(siteId, request);
    }

    @Operation(summary = "구역 목록")
    @GetMapping("/{siteId}/zones")
    public List<ZoneResponse> listZones(@PathVariable("siteId") Long siteId) {
        return siteService.listZones(siteId);
    }
}
