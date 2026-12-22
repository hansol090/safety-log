package com.safetylog.controller;

import com.safetylog.dto.QrInfoResponse;
import com.safetylog.dto.QrScanResponse;
import com.safetylog.security.LoginUser;
import com.safetylog.service.QrService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

// 장비 QR API (이미지·재발급은 관리자, 찍었을 때 조회는 로그인 사용자)
@Tag(name = "QR", description = "장비 QR 라벨과 QR 점검")
@RestController
@RequestMapping("/api")
public class QrController {

    // QR 서비스
    private final QrService qrService;

    public QrController(QrService qrService) {
        this.qrService = qrService;
    }

    @Operation(summary = "장비 QR 이미지", description = "관리자 전용. 라벨에 인쇄할 PNG를 내려줍니다.")
    @GetMapping("/equipment/{id}/qr")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> qrImage(@PathVariable("id") Long id) {
        // 성공할 때만 PNG로 응답 (produces로 고정하면 404 같은 에러도 PNG로 보내려다 JSON 에러가 깨질 수 있음)
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(qrService.qrImage(id));
    }

    @Operation(summary = "QR 재발급", description = "관리자 전용. 라벨 분실·훼손 시 새 QR로 바꾸고 이전 QR은 무효가 됩니다.")
    @PostMapping("/equipment/{id}/qr/reissue")
    @PreAuthorize("hasRole('ADMIN')")
    public QrInfoResponse reissue(@PathVariable("id") Long id) {
        return qrService.reissue(id);
    }

    @Operation(summary = "QR 찍기",
            description = "장비 정보, 정기검사 만료 임박 여부, 남은 조치 수, 주기별 점검 상태. 협력사가 다른 회사 장비 QR을 찍으면 404.")
    @GetMapping("/qr/{token}")
    public QrScanResponse scan(@Parameter(hidden = true) @AuthenticationPrincipal LoginUser loginUser,
                               @PathVariable("token") String token) {
        return qrService.scan(loginUser, token);
    }
}
