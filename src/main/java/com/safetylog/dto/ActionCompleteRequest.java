package com.safetylog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 조치완료 요청
public record ActionCompleteRequest(
        // 조치 내용 (필수)
        @NotBlank(message = "어떻게 조치했는지 적어 주세요.")
        @Size(max = 500, message = "조치 내용은 500자까지 쓸 수 있어요.")
        String note,

        // 조치 사진 ID (선택, 본인이 올린 사진)
        Long photoFileId
) {
}
