package com.safetylog.dto;

// 참석자 타입을 짧은 이름으로 쓰기 위해 가져옴 (긴 이름 앞에는 @Valid 같은 어노테이션을 붙일 수 없음)
import com.safetylog.dto.TbmAttendeeRequest.Attendee;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// TBM 일지 작성 요청 (작업일은 받지 않음: 서버가 오늘 날짜로 정함)
public record TbmRequest(
        // 사업장
        @NotNull(message = "사업장을 선택해 주세요.")
        Long siteId,

        // 작업 구역 (선택)
        Long zoneId,

        // 오늘 작업 내용
        @NotBlank(message = "작업 내용을 적어 주세요.")
        @Size(max = 500, message = "작업 내용은 500자까지 쓸 수 있어요.")
        String workContent,

        // 위험 요인과 대책
        @NotBlank(message = "오늘 작업의 위험 요인과 대책을 적어 주세요.")
        @Size(max = 1000, message = "위험 요인과 대책은 1000자까지 쓸 수 있어요.")
        String hazards,

        // 회의 사진 ID (선택, 본인이 올린 사진)
        Long photoFileId,

        // 참석자 (1명 이상)
        @NotNull(message = "참석자를 입력해 주세요.")
        @Size(min = 1, max = 100, message = "참석자는 1명 이상 100명 이하예요.")
        List<@Valid @NotNull Attendee> attendees
) {
}
