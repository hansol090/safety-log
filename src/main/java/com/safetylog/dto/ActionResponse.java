package com.safetylog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.safetylog.entity.ActionHistory;
import com.safetylog.entity.ActionStatus;
import com.safetylog.entity.CorrectiveAction;
import com.safetylog.entity.Company;
import com.safetylog.entity.Equipment;
import com.safetylog.entity.StoredFile;
import com.safetylog.entity.Zone;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 조치 응답 (목록은 이력 없이, 상세는 이력 포함)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActionResponse(
        Long id,
        // 대상: 장비(장비 ID·관리번호) 또는 구역(구역 ID·이름) 중 하나
        Long equipmentId,
        String manageNo,
        Long zoneId,
        String zoneName,
        // 사업장 이름
        String siteName,
        // 할당할 때 기본으로 고를 회사 (장비면 반입 회사, 구역이면 없음)
        Long ownerCompanyId,
        // 불량이 나온 점검 기록 ID
        Long inspectionId,
        // 불량 항목 내용과 불량 사유·사진
        String itemContent,
        String failNote,
        String failPhotoUrl,
        // 담당 회사 (미할당이면 없음)
        Long assigneeCompanyId,
        String assigneeCompanyName,
        // 원청 지시사항, 할당한 사람·시각
        String instruction,
        String assignedByName,
        LocalDateTime assignedAt,
        ActionStatus status,
        LocalDate dueDate,
        // 기한 지남 여부 (확인완료면 false)
        boolean overdue,
        String actionNote,
        String actionPhotoUrl,
        LocalDateTime createdAt,
        List<History> histories
) {
    // 이력 한 줄
    public record History(ActionStatus fromStatus, ActionStatus toStatus, String changedByName,
                          String comment, LocalDateTime changedAt) {
        public static History from(ActionHistory h) {
            return new History(h.getFromStatus(), h.getToStatus(), h.getChangedBy().getName(),
                    h.getComment(), h.getChangedAt());
        }
    }

    // 목록용
    public static ActionResponse summary(CorrectiveAction a, LocalDate today) {
        return of(a, today, null);
    }

    // 상세용 (이력 포함)
    public static ActionResponse detail(CorrectiveAction a, LocalDate today, List<ActionHistory> histories) {
        return of(a, today, histories.stream().map(History::from).toList());
    }

    // 공통 변환
    private static ActionResponse of(CorrectiveAction a, LocalDate today, List<History> histories) {
        Equipment e = a.getEquipment();
        Zone z = a.getZone();
        Company assignee = a.getAssigneeCompany();
        return new ActionResponse(a.getId(),
                e == null ? null : e.getId(), e == null ? null : e.getManageNo(),
                z == null ? null : z.getId(), z == null ? null : z.getName(),
                a.getSite().getName(), e == null ? null : e.getOwnerCompany().getId(),
                a.getAnswer().getInspection().getId(), a.getAnswer().getContent(), a.getAnswer().getNote(),
                urlOf(a.getAnswer().getPhoto()),
                assignee == null ? null : assignee.getId(), assignee == null ? null : assignee.getName(),
                a.getInstruction(), a.getAssignedBy() == null ? null : a.getAssignedBy().getName(), a.getAssignedAt(),
                a.getStatus(), a.getDueDate(),
                a.isOverdue(today), a.getActionNote(), urlOf(a.getActionPhoto()), a.getCreatedAt(), histories);
    }

    // 사진 주소 (없으면 null)
    private static String urlOf(StoredFile file) {
        return file == null ? null : "/api/files/" + file.getFileKey();
    }
}
