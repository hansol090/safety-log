package com.safetylog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.safetylog.entity.Inspection;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.entity.InspectionResult;

import java.time.LocalDateTime;
import java.util.List;

// 점검 기록 응답 (목록은 summary로 항목 없이, 상세는 detail로 항목 포함)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InspectionResponse(
        Long id,
        Long equipmentId,
        String manageNo,
        Long zoneId,
        String zoneName,
        Long templateId,
        String templateName,
        InspectionCycle cycle,
        String periodKey,
        InspectionResult result,
        String inspectorName,
        String memo,
        LocalDateTime inspectedAt,
        List<Answer> answers
) {
    // 항목별 답 (사진은 바로 띄울 수 있는 주소로)
    public record Answer(int seq, String content, boolean ok, String note, String photoUrl) {
    }

    // 목록용 (항목 제외)
    public static InspectionResponse summary(Inspection i) {
        return of(i, null);
    }

    // 상세용 (항목 포함)
    public static InspectionResponse detail(Inspection i) {
        List<Answer> answers = i.getAnswers().stream()
                .map(a -> new Answer(a.getSeq(), a.getContent(), a.isOk(), a.getNote(),
                        // 사진이 있으면 이미지 주소, 없으면 null
                        a.getPhoto() == null ? null : "/api/files/" + a.getPhoto().getFileKey()))
                .toList();
        return of(i, answers);
    }

    // 공통 변환 (장비 점검이면 장비 칸, 구역 점검이면 구역 칸만 채움: 빈 칸은 JSON에서 빠짐)
    private static InspectionResponse of(Inspection i, List<Answer> answers) {
        var e = i.getEquipment();
        var z = i.getZone();
        return new InspectionResponse(i.getId(), e == null ? null : e.getId(), e == null ? null : e.getManageNo(),
                z == null ? null : z.getId(), z == null ? null : z.getName(),
                i.getTemplate().getId(), i.getTemplate().getName(), i.getCycle(), i.getPeriodKey(),
                i.getResult(), i.getInspector().getName(), i.getMemo(), i.getInspectedAt(), answers);
    }
}
