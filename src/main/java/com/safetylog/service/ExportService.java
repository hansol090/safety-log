package com.safetylog.service;

import com.safetylog.entity.*;
import com.safetylog.excel.ExcelWriter;
import com.safetylog.excel.ExportFile;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.CorrectiveActionRepository;
import com.safetylog.repository.InspectionRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// 엑셀 내려받기: 점검 기록(기간별), 조치 현황 (협력사는 자기 회사 것만)
@Service
@Transactional(readOnly = true)
public class ExportService {

    // 한 번에 받을 수 있는 최대 기간 (분기 한 번 = 약 92일, 너무 큰 파일을 막음)
    static final int MAX_EXPORT_DAYS = 92;

    // 점검 기록 저장소
    private final InspectionRepository inspectionRepository;
    // 조치 저장소
    private final CorrectiveActionRepository actionRepository;
    // 서버 시계
    private final Clock clock;

    public ExportService(InspectionRepository inspectionRepository, CorrectiveActionRepository actionRepository,
                         Clock clock) {
        this.inspectionRepository = inspectionRepository;
        this.actionRepository = actionRepository;
        this.clock = clock;
    }

    // 점검 기록 엑셀 (기간을 안 주면 이번 달 1일 ~ 오늘), 시트 2개: 점검 기록, 불량 항목
    public ExportFile inspections(LoginUser loginUser, Long siteId, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = from == null ? today.withDayOfMonth(1) : from;
        LocalDate end = to == null ? today : to;
        // 시작일이 끝일보다 늦거나, 92일보다 길면 400 (끝일 포함이라 하루를 더해 셈)
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) + 1 > MAX_EXPORT_DAYS) {
            throw new CustomException(ErrorCode.INVALID_EXPORT_PERIOD);
        }
        Long companyId = companyScope(loginUser);
        // 끝일 하루 전체를 포함하려고 "끝일 다음 날 0시 미만"으로 조회
        var startAt = start.atStartOfDay();
        var endAt = end.plusDays(1).atStartOfDay();

        // 쿼리 2번: 점검 기록 목록, 불량 항목 목록
        List<Inspection> inspections = inspectionRepository.findForExport(siteId, companyId, startAt, endAt);
        List<InspectionAnswer> failed = inspectionRepository.findFailedAnswersForExport(siteId, companyId,
                startAt, endAt);
        // 점검 기록별 불량 항목 수 (점검 ID → 개수)
        Map<Long, Long> failedCount = failed.stream()
                .collect(Collectors.groupingBy(a -> a.getInspection().getId(), Collectors.counting()));
        // 불량 항목 시트에서 장비 정보를 쓰려고 점검 ID → 점검 기록
        Map<Long, Inspection> byId = inspections.stream()
                .collect(Collectors.toMap(Inspection::getId, Function.identity()));

        List<List<Object>> inspectionRows = new ArrayList<>();
        for (Inspection i : inspections) {
            Equipment e = i.getEquipment();
            inspectionRows.add(row(i.getInspectedAt(), e.getSite().getName(), e.getManageNo(), e.getType().getName(),
                    e.getOwnerCompany().getName(), cycleLabel(i.getCycle()), i.getPeriodKey(),
                    i.getInspector().getName(), resultLabel(i.getResult()), failedCount.getOrDefault(i.getId(), 0L),
                    i.getMemo()));
        }

        List<List<Object>> failedRows = new ArrayList<>();
        for (InspectionAnswer a : failed) {
            Inspection i = byId.get(a.getInspection().getId());
            // 두 쿼리 사이에 들어온 기록은 첫 번째 목록에 없을 수 있어 건너뜀
            if (i == null) {
                continue;
            }
            Equipment e = i.getEquipment();
            failedRows.add(row(i.getInspectedAt(), e.getManageNo(), e.getType().getName(),
                    e.getOwnerCompany().getName(), cycleLabel(i.getCycle()), a.getSeq(), a.getContent(),
                    a.getNote()));
        }

        byte[] content = ExcelWriter.write(List.of(
                new ExcelWriter.Sheet("점검 기록", List.of("점검 일시", "사업장", "관리번호", "장비 종류", "반입 회사",
                        "주기", "기간", "점검자", "결과", "불량 항목 수", "메모"), inspectionRows),
                new ExcelWriter.Sheet("불량 항목", List.of("점검 일시", "관리번호", "장비 종류", "반입 회사", "주기",
                        "항목 번호", "항목", "불량 사유"), failedRows)));
        return new ExportFile("점검기록_" + start + "_" + end + ".xlsx", content);
    }

    // 조치 현황 엑셀 (상태를 안 주면 전체, 기한 지난 일수는 오늘 기준)
    public ExportFile actions(LoginUser loginUser, Long siteId, ActionStatus status) {
        LocalDate today = LocalDate.now(clock);
        List<List<Object>> rows = new ArrayList<>();
        for (CorrectiveAction a : actionRepository.findForExport(siteId, companyScope(loginUser), status)) {
            Equipment e = a.getEquipment();
            // 기한이 지났으면 지난 일수, 아니면 빈칸
            Long overdueDays = a.isOverdue(today) ? ChronoUnit.DAYS.between(a.getDueDate(), today) : null;
            // 대상: 장비면 관리번호·종류, 구역이면 구역 이름과 "구역"
            String target = e != null ? e.getManageNo() : a.getZone().getName();
            String kind = e != null ? e.getType().getName() : "구역";
            rows.add(row(a.getId(), a.getSite().getName(), target, kind,
                    a.getAnswer().getContent(), a.getAnswer().getNote(),
                    a.getAssigneeCompany() == null ? "미할당" : a.getAssigneeCompany().getName(),
                    statusLabel(a.getStatus()), a.getCreatedAt(), a.getDueDate(), overdueDays, a.getActionNote()));
        }
        byte[] content = ExcelWriter.write(List.of(
                new ExcelWriter.Sheet("조치 현황", List.of("조치 번호", "사업장", "대상(관리번호·구역)", "종류", "불량 항목",
                        "불량 사유", "담당 회사", "상태", "요청 일시", "기한", "기한 지난 일수", "조치 내용"), rows)));
        return new ExportFile("조치현황_" + today + ".xlsx", content);
    }

    // 협력사면 토큰의 회사 ID로 범위를 강제, 원청(관리자·점검자)은 전체
    private static Long companyScope(LoginUser loginUser) {
        return loginUser.role() == Role.CONTRACTOR ? loginUser.companyId() : null;
    }

    // 칸 값들을 한 줄로 (null도 그대로 넣기 위해 List.of 대신 사용)
    private static List<Object> row(Object... values) {
        return java.util.Arrays.asList(values);
    }

    // 주기 → 화면에 보일 한글
    static String cycleLabel(InspectionCycle cycle) {
        return switch (cycle) {
            case ENTRY -> "반입";
            case DAILY -> "일일";
            case WEEKLY -> "주간";
            case MONTHLY -> "월간";
        };
    }

    // 결과 → 한글
    static String resultLabel(InspectionResult result) {
        return result == InspectionResult.PASS ? "양호" : "불량";
    }

    // 조치 상태 → 한글
    static String statusLabel(ActionStatus status) {
        return switch (status) {
            case UNASSIGNED -> "미할당";
            case REQUESTED -> "요청";
            case IN_PROGRESS -> "조치중";
            case DONE -> "조치완료";
            case VERIFIED -> "확인완료";
        };
    }
}
