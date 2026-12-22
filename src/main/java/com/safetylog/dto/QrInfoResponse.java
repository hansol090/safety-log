package com.safetylog.dto;

// QR 재발급 결과 (새 QR이 가리키는 주소)
public record QrInfoResponse(Long equipmentId, String manageNo, String scanUrl) {
}
