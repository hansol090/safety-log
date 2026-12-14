package com.safetylog.service;

import com.safetylog.entity.Role;
import com.safetylog.entity.User;
import com.safetylog.security.LoginUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

// 액세스 토큰(JWT) 발급과 검증
@Service
public class JwtService {

    // 토큰 서명·검증에 쓰는 비밀키
    private final SecretKey secretKey;

    // 토큰 유효 시간 (밀리초)
    private final long expirationMillis;

    // application.yml의 jwt.secret(환경변수 JWT_SECRET), jwt.expiration-ms(기본 30분) 값을 주입받음
    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms}") long expirationMillis) {
        // 만료 시간 저장
        this.expirationMillis = expirationMillis;

        // 비밀키를 바이트로 바꿈
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);

        // HMAC-SHA256에 필요한 최소 길이(32바이트)보다 짧으면 서버를 띄우지 않음
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT_SECRET은 UTF-8 기준 32바이트 이상이어야 합니다.");
        }

        // 서명용 키 생성
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    // 토큰 발급: 사용자 ID(subject)와 역할·소속 회사(claim)를 담음
    // 역할과 회사를 토큰에 넣어 두면 요청마다 DB에서 사용자를 다시 조회하지 않아도 권한을 검사할 수 있음
    public String generateToken(User user) {
        // 발급 시각
        Date now = new Date();
        // 만료 시각
        Date expiration = new Date(now.getTime() + expirationMillis);

        return Jwts.builder()
                // 사용자 ID
                .subject(String.valueOf(user.getId()))
                // 역할 (ADMIN / INSPECTOR / CONTRACTOR)
                .claim("role", user.getRole().name())
                // 소속 회사 ID (지연 로딩이라도 ID는 조회 없이 꺼낼 수 있음)
                .claim("companyId", user.getCompany().getId())
                .issuedAt(now)
                .expiration(expiration)
                // 비밀키로 서명
                .signWith(secretKey)
                .compact();
    }

    // 토큰 검증 후 로그인 사용자 정보 꺼내기 (서명이 틀리거나 만료됐으면 예외 발생)
    public LoginUser parse(String token) {
        // 서명·만료 검증 후 내용 꺼내기
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        // 숫자 claim은 JSON에서 Integer나 Long으로 올 수 있어 Number로 받아 변환
        Number companyId = claims.get("companyId", Number.class);
        // 내용이 빠진 토큰은 잘못된 토큰으로 처리 (필터에서 401로 이어짐)
        if (companyId == null || claims.get("role") == null) {
            throw new IllegalArgumentException("토큰에 역할 또는 회사 정보가 없습니다.");
        }

        return new LoginUser(
                // subject가 숫자가 아니면 NumberFormatException(IllegalArgumentException의 하위)이 발생
                Long.valueOf(claims.getSubject()),
                // 모르는 역할 이름이면 IllegalArgumentException 발생
                Role.valueOf(claims.get("role", String.class)),
                companyId.longValue()
        );
    }
}
