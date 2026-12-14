package com.safetylog.dto;

import com.safetylog.entity.InspectionCycle;
import com.safetylog.entity.InspectionTarget;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// 점검표 등록 요청
public record ChecklistTemplateRequest(
    // 점검표 이름
    @NotBlank(message = "점검표 이름을 입력해 주세요.")
    @Size(max = 100, message = "점검표 이름은 100자 이하여야 합니다.")
    String name,
    // 점검 대상 (ZONE / EQUIPMENT)
    @NotNull(message = "점검 대상을 선택해 주세요.")
    InspectionTarget target,
    // 장비 점검표일 때 장비 종류 ID (구역 점검표는 비워 둠)
    Long equipmentTypeId,
    // 주기 (ENTRY / DAILY / WEEKLY / MONTHLY)
    @NotNull(message = "점검 주기를 선택해 주세요.")
    InspectionCycle cycle,
    // 점검 항목 (1~50개, 각 200자 이하, 입력 순서가 화면 순서)
    @NotEmpty(message = "점검 항목을 하나 이상 입력해 주세요.")
    @Size(max = 50, message = "점검 항목은 50개까지 넣을 수 있어요.")
    List<@NotBlank(message = "빈 항목은 넣을 수 없어요.")
         @Size(max = 200, message = "항목은 200자 이하여야 합니다.") String> items
) {}
