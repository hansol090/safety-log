package com.safetylog.dto;

import jakarta.validation.constraints.Size;

// 확인·반려 요청 (반려 사유 필수 여부는 엔티티가 검사)
public record ActionCommentRequest(
        // 확인 의견 또는 반려 사유
        @Size(max = 500, message = "500자까지 쓸 수 있어요.")
        String comment
) {
}
