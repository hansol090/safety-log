package com.safetylog.entity;

import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.*;

// 점검 기록: 장비(또는 구역) 하나를 점검표 하나로 한 번 점검한 결과
@Entity
@Table(name = "inspections")
public class Inspection {

    // 기본 키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 점검 대상 구분
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionTarget target;

    // 점검한 장비 (장비 점검일 때)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    // 점검한 구역 (구역 점검일 때)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id")
    private Zone zone;

    // 사용한 점검표
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id")
    private ChecklistTemplate template;

    // 점검 주기 (점검표에서 복사)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InspectionCycle cycle;

    // 점검 기간 키 (예: 2026-12-14, 2026-W51, 2026-12)
    @Column(name = "period_key", nullable = false, length = 10)
    private String periodKey;

    // 점검한 사람
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_id")
    private User inspector;

    // 결과
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InspectionResult result;

    // 전체 메모
    @Column(length = 500)
    private String memo;

    // 점검 시각 (서버 시계 기준)
    @Column(name = "inspected_at", nullable = false)
    private LocalDateTime inspectedAt;

    // 항목별 답 (점검 기록과 함께 저장, 순서대로)
    @OneToMany(mappedBy = "inspection", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq ASC")
    private List<InspectionAnswer> answers = new ArrayList<>();

    // JPA 기본 생성자
    protected Inspection() {
    }

    // 점검 항목 하나에 대한 입력 (사진은 서비스가 본인 사진인지 확인한 뒤 넘김)
    public record AnswerInput(int seq, boolean ok, String note, StoredFile photo) {
    }

    // 장비 점검 기록 만들기: 점검표의 모든 항목에 정확히 한 번씩 답했는지, 불량에 사유가 있는지 검사
    public static Inspection ofEquipment(Equipment equipment, ChecklistTemplate template, User inspector,
                                         LocalDateTime now, List<AnswerInput> inputs, String memo) {
        Inspection inspection = build(template, inspector, now, inputs, memo);
        inspection.target = InspectionTarget.EQUIPMENT;
        inspection.equipment = equipment;
        return inspection;
    }

    // 구역 점검 기록 만들기 (9일 차): 규칙은 장비 점검과 같고 대상만 구역
    public static Inspection ofZone(Zone zone, ChecklistTemplate template, User inspector,
                                    LocalDateTime now, List<AnswerInput> inputs, String memo) {
        Inspection inspection = build(template, inspector, now, inputs, memo);
        inspection.target = InspectionTarget.ZONE;
        inspection.zone = zone;
        return inspection;
    }

    // 장비·구역 공통: 항목 답 검사, 기간 키, 결과 계산
    private static Inspection build(ChecklistTemplate template, User inspector, LocalDateTime now,
                                    List<AnswerInput> inputs, String memo) {
        // 항목 번호 → 답 (같은 번호가 두 번 오면 잘못된 입력)
        Map<Integer, AnswerInput> bySeq = new HashMap<>();
        for (AnswerInput input : inputs) {
            if (bySeq.put(input.seq(), input) != null) {
                throw new CustomException(ErrorCode.INVALID_ANSWERS);
            }
        }
        // 점검표 항목 번호와 답한 항목 번호가 정확히 같아야 함 (빠진 항목·없는 항목 모두 거절)
        Set<Integer> itemSeqs = new HashSet<>();
        template.getItems().forEach(item -> itemSeqs.add(item.getSeq()));
        if (!itemSeqs.equals(bySeq.keySet())) {
            throw new CustomException(ErrorCode.INVALID_ANSWERS);
        }

        Inspection inspection = new Inspection();
        inspection.template = template;
        inspection.cycle = template.getCycle();
        inspection.periodKey = PeriodKey.of(template.getCycle(), now.toLocalDate());
        inspection.inspector = inspector;
        inspection.inspectedAt = now;
        inspection.memo = blankToNull(memo);

        // 불량이 하나라도 있으면 FAIL
        boolean allOk = true;
        // 점검표 순서대로 답을 붙임 (항목 내용은 점검표에서 복사)
        for (ChecklistItem item : template.getItems()) {
            AnswerInput input = bySeq.get(item.getSeq());
            String note = blankToNull(input.note());
            // 불량인데 사유가 없으면 거절 (나중에 조치할 때 무엇이 문제였는지 알아야 함)
            if (!input.ok() && note == null) {
                throw new CustomException(ErrorCode.FAIL_NOTE_REQUIRED);
            }
            allOk &= input.ok();
            inspection.answers.add(new InspectionAnswer(inspection, item.getSeq(), item.getContent(),
                    input.ok(), note, input.photo()));
        }
        inspection.result = allOk ? InspectionResult.PASS : InspectionResult.FAIL;
        return inspection;
    }

    // 공백만 있는 글은 없는 것으로 취급
    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    public Long getId() {
        return id;
    }

    public InspectionTarget getTarget() {
        return target;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public Zone getZone() {
        return zone;
    }

    public ChecklistTemplate getTemplate() {
        return template;
    }

    public InspectionCycle getCycle() {
        return cycle;
    }

    public String getPeriodKey() {
        return periodKey;
    }

    public User getInspector() {
        return inspector;
    }

    public InspectionResult getResult() {
        return result;
    }

    public String getMemo() {
        return memo;
    }

    public LocalDateTime getInspectedAt() {
        return inspectedAt;
    }

    public List<InspectionAnswer> getAnswers() {
        return answers;
    }
}
