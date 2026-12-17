package com.safetylog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

// 늦게 온 참석자 추가 요청
public record TbmAttendeeRequest(
        @NotNull(message = "참석자를 입력해 주세요.")
        @Size(min = 1, max = 100, message = "참석자는 1명 이상 100명 이하예요.")
        List<@Valid @NotNull Attendee> attendees
) {
    // 참석자 한 명 (이름 + 소속)
    public record Attendee(
            @NotBlank(message = "참석자 이름을 적어 주세요.")
            @Size(max = 30, message = "이름은 30자까지 쓸 수 있어요.")
            String name,

            @NotBlank(message = "참석자 소속을 적어 주세요.")
            @Size(max = 100, message = "소속은 100자까지 쓸 수 있어요.")
            String companyName
    ) {
    }
}
