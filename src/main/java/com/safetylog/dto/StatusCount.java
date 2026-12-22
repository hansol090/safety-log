package com.safetylog.dto;

import com.safetylog.entity.ActionStatus;

// 상태별 건수 (JPQL에서 group by 결과를 바로 이 모양으로 받음)
public record StatusCount(ActionStatus status, Long count) {
}
