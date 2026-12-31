package com.safetylog.service;

import com.safetylog.dto.*;
import com.safetylog.entity.*;
import com.safetylog.repository.*;
import com.safetylog.security.LoginUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

// 대시보드: 오늘 점검 진행률, 장비·조치 현황, 기한 지난 조치, 오늘 TBM, 높은 위험 평가를 한 번에 모음
@Service
@Transactional(readOnly = true)
public class DashboardService {

    // 대시보드에 보여 줄 높은 위험 평가 수
    private static final int RISK_HIGHLIGHT_LIMIT = 5;
    // 진행률을 보여 줄 정기 점검 주기
    private static final List<InspectionCycle> CYCLES =
            List.of(InspectionCycle.DAILY, InspectionCycle.WEEKLY, InspectionCycle.MONTHLY);

    // 장비 저장소
    private final EquipmentRepository equipmentRepository;
    // 점검표 저장소 (사용 중 점검표 목록)
    private final ChecklistTemplateRepository templateRepository;
    // 점검 기록 저장소 (이번 기간 완료 목록)
    private final InspectionRepository inspectionRepository;
    // 조치 저장소
    private final CorrectiveActionRepository actionRepository;
    // TBM 저장소
    private final TbmLogRepository tbmRepository;
    // 위험성평가 저장소
    private final RiskAssessmentRepository riskRepository;
    // 서버 시계
    private final Clock clock;

    public DashboardService(EquipmentRepository equipmentRepository, ChecklistTemplateRepository templateRepository,
                            InspectionRepository inspectionRepository, CorrectiveActionRepository actionRepository,
                            TbmLogRepository tbmRepository, RiskAssessmentRepository riskRepository, Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.templateRepository = templateRepository;
        this.inspectionRepository = inspectionRepository;
        this.actionRepository = actionRepository;
        this.tbmRepository = tbmRepository;
        this.riskRepository = riskRepository;
        this.clock = clock;
    }

    // 대시보드 조회 (사업장을 안 주면 전체, 협력사는 자기 회사 숫자만)
    public DashboardResponse get(LoginUser loginUser, Long siteId) {
        LocalDate today = LocalDate.now(clock);
        // 협력사면 회사 조건을 토큰의 회사 ID로 강제
        Long companyId = loginUser.role() == Role.CONTRACTOR ? loginUser.companyId() : null;

        // 1) 장비 목록 한 번 조회 → 상태별 대수와 점검 진행률 계산에 같이 사용
        List<Equipment> equipment = equipmentRepository.findForDashboard(siteId, companyId, EquipmentStatus.REMOVED);
        List<InspectionProgress.CycleProgress> inspections = inspectionProgress(equipment, today);

        // 2) 조치: 상태별 건수와 기한 지난 목록
        Map<ActionStatus, Long> openActions = new EnumMap<>(ActionStatus.class);
        for (ActionStatus status : ActionStatus.values()) {
            if (status != ActionStatus.VERIFIED) {
                openActions.put(status, 0L);
            }
        }
        actionRepository.countOpenByStatus(companyId, siteId, ActionStatus.VERIFIED)
                .forEach(c -> openActions.put(c.status(), c.count()));
        List<DashboardResponse.OverdueAction> overdue = actionRepository
                .findOverdue(companyId, siteId, today, ActionStatus.VERIFIED).stream()
                .map(a -> new DashboardResponse.OverdueAction(a.getId(),
                        a.getEquipment() == null ? null : a.getEquipment().getId(),
                        a.getEquipment() == null ? null : a.getEquipment().getManageNo(),
                        a.getZone() == null ? null : a.getZone().getName(),
                        a.getAnswer().getContent(), a.getAssigneeCompany().getName(),
                        a.getStatus(), a.getDueDate(), ChronoUnit.DAYS.between(a.getDueDate(), today)))
                .toList();

        // 3) 오늘 TBM
        List<TbmResponse> tbmLogs = tbmRepository.search(siteId, companyId, today, today).stream()
                .map(TbmResponse::summary).toList();
        int attendees = tbmLogs.stream().mapToInt(TbmResponse::attendeeCount).sum();

        // 4) 높음 이상 항목이 있는 최근 위험성평가 (승인된 것만, 작업자에게 공유하는 자료라 회사 조건 없음)
        List<RiskHighlight> highRisks = riskRepository.findHighlights(siteId,
                List.of(RiskLevel.HIGH, RiskLevel.VERY_HIGH), RiskStatus.APPROVED,
                PageRequest.of(0, RISK_HIGHLIGHT_LIMIT));
        // 5) 위험성평가 승인 대기·반려 수 (원청: 전체, 협력사: 자기 회사 것)
        DashboardResponse.RiskReview riskReview = new DashboardResponse.RiskReview(
                riskRepository.countByStatus(RiskStatus.SUBMITTED, siteId, companyId),
                riskRepository.countByStatus(RiskStatus.REJECTED, siteId, companyId));

        return new DashboardResponse(today, inspections, equipmentStatusCounts(equipment), openActions, overdue,
                new DashboardResponse.TbmSummary(tbmLogs.size(), attendees, tbmLogs), highRisks, riskReview);
    }

    // 일일·주간·월간 진행률 (쿼리 2번: 사용 중 점검표 목록, 이번 기간 완료 목록)
    private List<InspectionProgress.CycleProgress> inspectionProgress(List<Equipment> equipment, LocalDate today) {
        Set<ActiveTemplateKey> activeTemplates = new HashSet<>(templateRepository.findActiveEquipmentKeys());
        List<String> periodKeys = CYCLES.stream().map(c -> PeriodKey.of(c, today)).toList();
        Set<DoneInspection> done = new HashSet<>(inspectionRepository.findDone(CYCLES, periodKeys));
        // 엔티티를 계산용 값으로 바꿈 (계산 로직이 DB·JPA를 몰라도 되게)
        List<InspectionProgress.Target> targets = equipment.stream()
                .map(e -> new InspectionProgress.Target(e.getId(), e.getType().getId(), e.getManageNo(),
                        e.getType().getName(), e.getOwnerCompany().getName(), e.getStatus()))
                .toList();
        return CYCLES.stream()
                .map(c -> InspectionProgress.of(c, PeriodKey.of(c, today), targets, activeTemplates, done))
                .toList();
    }

    // 장비 상태별 대수 (반출 제외, 0대인 상태도 0으로 보여 줌)
    private Map<EquipmentStatus, Long> equipmentStatusCounts(List<Equipment> equipment) {
        Map<EquipmentStatus, Long> counts = new EnumMap<>(EquipmentStatus.class);
        for (EquipmentStatus status : EquipmentStatus.values()) {
            if (status != EquipmentStatus.REMOVED) {
                counts.put(status, 0L);
            }
        }
        equipment.forEach(e -> counts.merge(e.getStatus(), 1L, Long::sum));
        return counts;
    }
}
