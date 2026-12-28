package com.safetylog.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 정해진 시각에 미점검 알림을 만드는 예약 작업 (기본: 매일 16시, 테스트에서는 꺼 둠)
@Component
public class MissedInspectionJob {

    // 작업 결과 로그
    private static final Logger log = LoggerFactory.getLogger(MissedInspectionJob.class);

    // 알림 만드는 서비스
    private final MissedInspectionService missedInspectionService;

    public MissedInspectionJob(MissedInspectionService missedInspectionService) {
        this.missedInspectionService = missedInspectionService;
    }

    // 시각은 app.missed-inspection.cron으로 바꿀 수 있고, "-"이면 실행 안 함 (시간대는 한국 기준)
    @Scheduled(cron = "${app.missed-inspection.cron:0 0 16 * * *}", zone = "${app.time-zone:Asia/Seoul}")
    public void run() {
        int created = missedInspectionService.notifyDailyMissed();
        log.info("미점검 알림 {}건 생성", created);
    }
}
