package com.safetylog.security;

import com.safetylog.entity.Role;

// 토큰에서 꺼낸 로그인 사용자 정보 (컨트롤러에서 @AuthenticationPrincipal LoginUser로 받음)
// 요청마다 DB를 조회하지 않도록 역할과 소속 회사도 토큰에 담아 둠
public record LoginUser(
    // 사용자 ID
    Long id,
    // 역할 (권한 검사에 사용)
    Role role,
    // 소속 회사 ID (협력사 담당자가 자기 회사 조치만 보게 할 때 사용)
    Long companyId
) {}
