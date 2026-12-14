package com.safetylog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// 장비 등록 요청 (등록하면 반입 대기 상태로 시작)
public record EquipmentRequest(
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
    // 장비를 반입한 회사
    @NotNull(message = "반입 회사를 선택해 주세요.")
    Long ownerCompanyId,
    // 법정 정기검사 만료일 (선택, 예: 2027-03-31)
    LocalDate legalInspectionDue
) {}
