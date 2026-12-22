package com.safetylog.entity;

import java.security.SecureRandom;
import java.util.Base64;

// QR 토큰 만들기: 16바이트(128비트) 무작위 값을 주소에 쓸 수 있는 22글자로
public final class QrToken {

    // 예측할 수 없는 난수 생성기 (일반 Random은 다음 값을 추측할 수 있어 보안용으로 쓰지 않음)
    private static final SecureRandom RANDOM = new SecureRandom();

    // 인스턴스를 만들지 않는 도우미 클래스
    private QrToken() {
    }

    // 새 토큰 (영문 대소문자·숫자·'-'·'_'만 사용, '=' 채움 없이 22글자)
    public static String generate() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
