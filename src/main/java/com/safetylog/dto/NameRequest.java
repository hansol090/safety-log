package com.safetylog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 이름 하나만 받는 등록 요청 (구역, 장비 종류)
public record NameRequest(
    // 이름 (필수, 50자 이하)
    @NotBlank(message = "이름을 입력해 주세요.")
    @Size(max = 50, message = "이름은 50자 이하여야 합니다.")
    String name
) {}
