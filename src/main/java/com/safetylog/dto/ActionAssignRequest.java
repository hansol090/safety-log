package com.safetylog.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

// 조치 할당 요청 (기한이 오늘보다 앞인지는 엔티티가 검사)
public record ActionAssignRequest(
    // 조치를 맡길 회사
    @NotNull(message = "담당 회사를 선택해 주세요.")
    Long companyId,
    // 조치 기한
    @NotNull(message = "기한을 정해 주세요.")
    LocalDate dueDate,
    // 지시사항 (선택)
    @Size(max = 500, message = "지시사항은 500자까지 쓸 수 있어요.")
    String instruction
) {}
