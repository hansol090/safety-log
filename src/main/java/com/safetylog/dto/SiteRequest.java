package com.safetylog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 사업장 등록 요청
public record SiteRequest(
    // 사업장 이름 (필수, 100자 이하)
    @NotBlank(message = "사업장 이름을 입력해 주세요.")
    @Size(max = 100, message = "사업장 이름은 100자 이하여야 합니다.")
    String name,
    // 주소 (선택, 255자 이하)
    @Size(max = 255, message = "주소는 255자 이하여야 합니다.")
    String address
) {}
