package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

// 위험성평가 항목: 작업 하나의 위험 요인 하나를 평가
@Entity
@Table(name = "risk_items")
public class RiskItem {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 어느 평가의 항목인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id")
    private RiskAssessment assessment;

    // 순서
    @Column(nullable = false)
    private int seq;

    // 작업
    @Column(nullable = false, length = 200)
    private String task;

    // 위험 요인
    @Column(nullable = false, length = 200)
    private String hazard;

    // 빈도(가능성) 1~5
    @Column(nullable = false)
    private int frequency;

    // 강도(중대성) 1~4
    @Column(nullable = false)
    private int severity;

    // 위험성 점수 (빈도 × 강도, 저장해 두고 정렬·통계에 사용)
    @Column(nullable = false)
    private int score;

    // 위험성 등급
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RiskLevel level;

    // 감소 대책
    @Column(length = 500)
    private String measure;

    // 대책 후 빈도
    @Column(name = "residual_frequency")
    private Integer residualFrequency;

    // 대책 후 강도
    @Column(name = "residual_severity")
    private Integer residualSeverity;

    // 대책 후 점수
    @Column(name = "residual_score")
    private Integer residualScore;

    // JPA 기본 생성자
    protected RiskItem() {
    }

    // 평가 안에서만 만들도록 같은 패키지 전용 (점수·등급 계산과 규칙 검사를 여기서)
    RiskItem(RiskAssessment assessment, int seq, Input input) {
        // 빈도 1~5, 강도 1~4 범위 검사
        checkRange(input.frequency(), input.severity());
        this.assessment = assessment;
        this.seq = seq;
        this.task = input.task().trim();
        this.hazard = input.hazard().trim();
        this.frequency = input.frequency();
        this.severity = input.severity();
        this.score = frequency * severity;
        this.level = RiskLevel.of(score);

        String measureText = input.measure() == null || input.measure().isBlank() ? null : input.measure().trim();
        // 보통 이상인데 대책이 없으면 거절
        if (level.needsMeasure() && measureText == null) {
            throw new CustomException(ErrorCode.RISK_MEASURE_REQUIRED);
        }
        if (measureText != null) {
            // 대책이 있으면 대책 후 빈도·강도도 있어야 함
            if (input.residualFrequency() == null || input.residualSeverity() == null) {
                throw new CustomException(ErrorCode.INVALID_RESIDUAL_RISK);
            }
            checkRange(input.residualFrequency(), input.residualSeverity());
            int residual = input.residualFrequency() * input.residualSeverity();
            // 대책 후 점수는 원래보다 낮아야 함 (낮아지지 않는 대책은 대책이 아님)
            if (residual >= score) {
                throw new CustomException(ErrorCode.INVALID_RESIDUAL_RISK);
            }
            this.measure = measureText;
            this.residualFrequency = input.residualFrequency();
            this.residualSeverity = input.residualSeverity();
            this.residualScore = residual;
        }
    }

    // 항목 입력값
    public record Input(String task, String hazard, int frequency, int severity, String measure,
                        Integer residualFrequency, Integer residualSeverity) {
    }

    // 빈도·강도 범위 검사 (DB CHECK 제약 전에 알기 쉬운 오류로)
    private static void checkRange(int frequency, int severity) {
        if (frequency < 1 || frequency > 5 || severity < 1 || severity > 4) {
            throw new CustomException(ErrorCode.INVALID_RISK_SCALE);
        }
    }

    public int getSeq() {
        return seq;
    }

    public String getTask() {
        return task;
    }

    public String getHazard() {
        return hazard;
    }

    public int getFrequency() {
        return frequency;
    }

    public int getSeverity() {
        return severity;
    }

    public int getScore() {
        return score;
    }

    public RiskLevel getLevel() {
        return level;
    }

    public String getMeasure() {
        return measure;
    }

    public Integer getResidualFrequency() {
        return residualFrequency;
    }

    public Integer getResidualSeverity() {
        return residualSeverity;
    }

    public Integer getResidualScore() {
        return residualScore;
    }
}
