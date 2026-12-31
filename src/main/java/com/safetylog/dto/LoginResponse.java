package com.safetylog.dto;

import com.safetylog.entity.Role;

// 로그인·토큰 재발급 응답 (액세스 토큰과 화면에 보여줄 사용자 정보, 리프레시 토큰은 쿠키로 따로 전달)
public record LoginResponse(
    // 사용자 ID
    Long userId,
    // 이름
    String name,
    // 이메일
    String email,
    // 역할 (화면에서 메뉴를 나눌 때 사용)
    Role role,
    // 소속 회사 ID (화면에서 "내 회사 것인지" 판단할 때 사용, 권한 검사는 서버가 함)
    Long companyId,
    // 소속 회사 이름
    String companyName,
    // 액세스 토큰
    String token
) {}
