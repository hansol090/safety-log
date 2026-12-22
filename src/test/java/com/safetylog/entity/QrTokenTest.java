package com.safetylog.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// QR 토큰 단위 테스트
class QrTokenTest {

    @Test
    @DisplayName("토큰은 주소에 그대로 쓸 수 있는 22글자이고, 만들 때마다 다르다")
    void tokenShapeAndUniqueness() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String token = QrToken.generate();
            // 영문·숫자·'-'·'_'만, 22글자
            assertThat(token).matches("[A-Za-z0-9_-]{22}");
            tokens.add(token);
        }
        // 1000개 모두 다름
        assertThat(tokens).hasSize(1000);
    }

    @Test
    @DisplayName("장비를 등록하면 토큰이 생기고, 재발급하면 바뀐다")
    void equipmentToken() {
        Equipment equipment = new Equipment(null, null, "FL-001", null, null, null);
        String first = equipment.getQrToken();
        assertThat(first).isNotNull();
        // 이미 있으면 그대로
        assertThat(equipment.ensureQrToken()).isEqualTo(first);
        // 재발급하면 다른 값
        assertThat(equipment.reissueQrToken()).isNotEqualTo(first);
    }
}
