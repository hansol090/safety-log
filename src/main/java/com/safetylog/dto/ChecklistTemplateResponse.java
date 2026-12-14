package com.safetylog.dto;

import com.safetylog.entity.ChecklistTemplate;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.entity.InspectionTarget;

import java.util.List;

// 점검표 응답 (목록에서는 items 없이 itemCount만, 상세에서는 items까지)
public record ChecklistTemplateResponse(
    // 점검표 ID
    Long id,
    // 이름
    String name,
    // 대상
    InspectionTarget target,
    // 장비 종류 ID·이름 (구역 점검표는 null)
    Long equipmentTypeId,
    String equipmentTypeName,
    // 주기
    InspectionCycle cycle,
    // 사용 중 여부
    boolean active,
    // 항목 수
    int itemCount,
    // 항목 (상세에서만, 목록에서는 null)
    List<Item> items
) {
    // 항목 한 줄
    public record Item(int seq, String content) {}

    // 목록용 변환 (항목 내용은 빼고 개수만)
    public static ChecklistTemplateResponse summary(ChecklistTemplate t) {
        return of(t, null);
    }

    // 상세용 변환 (항목까지)
    public static ChecklistTemplateResponse detail(ChecklistTemplate t) {
        return of(t, t.getItems().stream().map(i -> new Item(i.getSeq(), i.getContent())).toList());
    }

    // 공통 변환
    private static ChecklistTemplateResponse of(ChecklistTemplate t, List<Item> items) {
        // 구역 점검표는 장비 종류가 없음
        Long typeId = t.getEquipmentType() == null ? null : t.getEquipmentType().getId();
        String typeName = t.getEquipmentType() == null ? null : t.getEquipmentType().getName();
        return new ChecklistTemplateResponse(t.getId(), t.getName(), t.getTarget(), typeId, typeName,
                t.getCycle(), t.isActive(), t.getItems().size(), items);
    }
}
