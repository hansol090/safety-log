package com.safetylog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.safetylog.entity.ActionHistory;
import com.safetylog.entity.ActionStatus;
import com.safetylog.entity.CorrectiveAction;
import com.safetylog.entity.StoredFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 조치 응답 (목록은 이력 없이, 상세는 이력 포함)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActionResponse(
        Long id,
        Long equipmentId,
        String manageNo,
        // 불량이 나온 점검 기록 ID
        Long inspectionId,
        // 불량 항목 내용과 불량 사유·사진
        String itemContent,
        String failNote,
        String failPhotoUrl,
        String assigneeCompanyName,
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
        return new ActionResponse(a.getId(), a.getEquipment().getId(), a.getEquipment().getManageNo(),
                a.getAnswer().getInspection().getId(), a.getAnswer().getContent(), a.getAnswer().getNote(),
                urlOf(a.getAnswer().getPhoto()), a.getAssigneeCompany().getName(), a.getStatus(), a.getDueDate(),
                a.isOverdue(today), a.getActionNote(), urlOf(a.getActionPhoto()), a.getCreatedAt(), histories);
    }

    // 사진 주소 (없으면 null)
    private static String urlOf(StoredFile file) {
        return file == null ? null : "/api/files/" + file.getFileKey();
    }
}
