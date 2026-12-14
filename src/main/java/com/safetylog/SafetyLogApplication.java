package com.safetylog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.ZoneId;
import java.util.TimeZone;

// 안전일지(SafetyLog) 서버 시작점
@SpringBootApplication
// @Scheduled 작업(만료 토큰 정리, 미실시 점검·기한 초과 알림 등)을 켜는 설정
@EnableScheduling
public class SafetyLogApplication {

    public static void main(String[] args) {
        // 서버(도커 컨테이너)는 UTC로 돌기 때문에, 스프링이 뜨기 전에 JVM 기본 시간대를 한국 시간으로 맞춤
        // (LexiVault에서 등록일이 9시간 이르게 저장됐던 문제를 처음부터 막기 위함)
        String zone = System.getenv().getOrDefault("APP_TIME_ZONE", "Asia/Seoul");
        // 잘못된 시간대 이름이면 여기서 바로 예외가 나서 잘못된 시간대로 뜨지 않음
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(zone)));
        // 스프링 애플리케이션 실행
        SpringApplication.run(SafetyLogApplication.class, args);
    }
}
