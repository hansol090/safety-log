package com.safetylog.dto;

import com.safetylog.entity.InspectionCycle;

// 사용 중인 장비 점검표가 있는 (장비 종류, 주기) 한 쌍 — 이 쌍이 있어야 그 장비가 점검 대상
public record ActiveTemplateKey(Long equipmentTypeId, InspectionCycle cycle) {
}
