package com.safetylog.service;

import com.safetylog.dto.ActiveTemplateKey;
import com.safetylog.dto.DoneInspection;
import com.safetylog.entity.EquipmentStatus;
import com.safetylog.entity.InspectionCycle;

import java.util.List;
import java.util.Set;

// 주기별 점검 진행률 계산 (DB 없이 계산만 하는 순수 로직이라 단위 테스트가 쉬움)
public final class InspectionProgress {

    // 인스턴스를 만들지 않는 도우미 클래스
    private InspectionProgress() {
    }

    // 계산에 필요한 장비 정보
    public record Target(Long equipmentId, Long typeId, String manageNo, String typeName,
                         String ownerCompanyName, EquipmentStatus status) {
    }

    // 아직 점검하지 않은 장비 한 대
    public record Missing(Long equipmentId, String manageNo, String typeName, String ownerCompanyName) {
    }

    // 주기 하나의 결과 (대상 수, 완료 수, 미점검 목록)
    public record CycleProgress(InspectionCycle cycle, String periodKey, int targetCount, int doneCount,
                                List<Missing> missing) {
    }

    // 주기 하나 계산: 대상은 '사용 가능' 상태이고 그 종류·주기의 사용 중 점검표가 있는 장비
    public static CycleProgress of(InspectionCycle cycle, String periodKey, List<Target> equipment,
                                   Set<ActiveTemplateKey> activeTemplates, Set<DoneInspection> done) {
        // 점검 대상 장비만 고르기 (사용 중지·반입 대기 장비, 점검표가 없는 종류는 제외)
        List<Target> targets = equipment.stream()
                .filter(e -> e.status() == EquipmentStatus.AVAILABLE)
                .filter(e -> activeTemplates.contains(new ActiveTemplateKey(e.typeId(), cycle)))
                .toList();
        // 대상 중 이번 기간 점검 기록이 없는 장비
        List<Missing> missing = targets.stream()
                .filter(e -> !done.contains(new DoneInspection(e.equipmentId(), cycle)))
                .map(e -> new Missing(e.equipmentId(), e.manageNo(), e.typeName(), e.ownerCompanyName()))
                .toList();
        return new CycleProgress(cycle, periodKey, targets.size(), targets.size() - missing.size(), missing);
    }
}
