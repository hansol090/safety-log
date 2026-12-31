package com.safetylog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// 협력사 장비 등록 신청·재신청 요청 (반입 회사는 로그인한 협력사로 정해지므로 받지 않음)
public record EquipmentApplyRequest(
    // 들어올 사업장
    @NotNull(message = "사업장을 선택해 주세요.")
    Long siteId,
    // 장비 종류
    @NotNull(message = "장비 종류를 선택해 주세요.")
    Long typeId,
    // 관리번호: QR 주소에 들어가므로 영문·숫자·하이픈만 (예: FL-001)
    @NotBlank(message = "관리번호를 입력해 주세요.")
    @Size(max = 30, message = "관리번호는 30자 이하여야 합니다.")
    @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "관리번호는 영문, 숫자, 하이픈(-)만 쓸 수 있어요.")
    String manageNo,
    // 모델명 (선택)
    @Size(max = 100, message = "모델명은 100자 이하여야 합니다.")
    String model,
    // 법정 정기검사 만료일 (선택)
    LocalDate legalInspectionDue
) {}
