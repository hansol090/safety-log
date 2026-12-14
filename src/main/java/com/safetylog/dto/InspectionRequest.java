package com.safetylog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// 점검 결과 저장 요청 (점검 날짜는 받지 않음: 서버 시계로 정해서 지난 날짜로 몰아 쓰기를 막음)
public record InspectionRequest(
        // 화면에 띄웠던 점검표 ID (점검 중에 점검표가 바뀌었는지 확인용)
        @NotNull(message = "점검표를 선택해 주세요.")
        Long templateId,

        // 항목별 답 (점검표 항목 수와 같아야 함, 개수 검사는 서비스·엔티티에서)
        @NotNull(message = "점검 결과를 입력해 주세요.")
        @Size(min = 1, max = 50, message = "점검 항목은 1개 이상 50개 이하예요.")
        List<@Valid @NotNull Answer> answers,

        // 전체 메모 (선택)
        @Size(max = 500, message = "메모는 500자까지 쓸 수 있어요.")
        String memo
) {
    // 항목 하나에 대한 답
    public record Answer(
            // 항목 순서 번호
            @NotNull(message = "항목 번호가 필요해요.")
            Integer seq,

            // 양호 여부 (true: 양호, false: 불량)
            @NotNull(message = "양호·불량을 선택해 주세요.")
            Boolean ok,

            // 불량 사유 (불량이면 필수)
            @Size(max = 200, message = "사유는 200자까지 쓸 수 있어요.")
            String note,

            // 첨부 사진 ID (선택, /api/files로 먼저 올린 본인 사진)
            Long photoFileId
    ) {
    }
}
