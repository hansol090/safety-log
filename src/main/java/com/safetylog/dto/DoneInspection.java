package com.safetylog.dto;

import com.safetylog.entity.InspectionCycle;

// 이번 기간에 점검을 마친 (장비, 주기) 한 쌍
public record DoneInspection(Long equipmentId, InspectionCycle cycle) {
}
