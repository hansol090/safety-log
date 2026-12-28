package com.safetylog.service;

import com.safetylog.dto.ChecklistTemplateResponse;
import com.safetylog.dto.InspectionFormResponse;
import com.safetylog.dto.InspectionRequest;
import com.safetylog.dto.InspectionResponse;
import com.safetylog.dto.ZoneInspectionFormResponse;
import com.safetylog.entity.*;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.ActionHistoryRepository;
import com.safetylog.repository.ChecklistTemplateRepository;
import com.safetylog.repository.CorrectiveActionRepository;
import com.safetylog.repository.EquipmentRepository;
import com.safetylog.repository.InspectionRepository;
import com.safetylog.repository.StoredFileRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.repository.ZoneRepository;
import com.safetylog.security.LoginUser;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 장비 점검 (반입·일일·주간·월간)과 구역 점검 (일일·주간·월간): 결과 저장과 장비 상태 반영
@Service
@Transactional(readOnly = true)
public class InspectionService {

    // 점검 기록 저장소
    private final InspectionRepository inspectionRepository;
    // 점검표 저장소
    private final ChecklistTemplateRepository templateRepository;
    // 사진 파일 저장소
    private final StoredFileRepository fileRepository;
    // 사용자 저장소 (점검자 연결)
    private final UserRepository userRepository;
    // 장비 저장소
    private final EquipmentRepository equipmentRepository;
    // 낙관적 락 버전 강제 증가에 사용
    private final EntityManager entityManager;
    // 서버 시계 (테스트에서 날짜를 바꿀 수 있게 주입)
    private final Clock clock;
    // 조치 요청 저장소 (불량 항목마다 자동 생성)
    private final CorrectiveActionRepository actionRepository;
    // 조치 이력 저장소
    private final ActionHistoryRepository historyRepository;
    // 조치 기본 기한 (점검일로부터 며칠)
    private final int actionDueDays;
    // 구역 저장소 (구역 점검)
    private final ZoneRepository zoneRepository;

    public InspectionService(InspectionRepository inspectionRepository, ChecklistTemplateRepository templateRepository,
                             StoredFileRepository fileRepository, UserRepository userRepository,
                             EquipmentRepository equipmentRepository, EntityManager entityManager, Clock clock,
                             CorrectiveActionRepository actionRepository, ActionHistoryRepository historyRepository,
                             @Value("${app.action-due-days:3}") int actionDueDays, ZoneRepository zoneRepository) {
        this.inspectionRepository = inspectionRepository;
        this.templateRepository = templateRepository;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.equipmentRepository = equipmentRepository;
        this.entityManager = entityManager;
        this.clock = clock;
        this.actionRepository = actionRepository;
        this.historyRepository = historyRepository;
        this.actionDueDays = actionDueDays;
        this.zoneRepository = zoneRepository;
    }

    // 점검 화면 정보: 장비의 종류·주기에 맞는 사용 중 점검표와 이번 기간 점검 여부
    public InspectionFormResponse getForm(LoginUser loginUser, Long equipmentId, InspectionCycle cycle) {
        // 볼 수 없는 장비면 404
        Equipment equipment = findVisible(loginUser, equipmentId);
        // 사용 중인 점검표 (없으면 404)
        ChecklistTemplate template = templateRepository
                .findByEquipmentTypeIdAndCycleAndActiveTrue(equipment.getType().getId(), cycle)
                .orElseThrow(() -> new CustomException(ErrorCode.NO_ACTIVE_TEMPLATE));
        // 오늘 기준 기간 키
        String periodKey = PeriodKey.of(cycle, LocalDateTime.now(clock).toLocalDate());
        boolean done = inspectionRepository.existsByEquipmentIdAndCycleAndPeriodKey(equipmentId, cycle, periodKey);
        return new InspectionFormResponse(equipment.getId(), equipment.getManageNo(), equipment.getStatus(),
                periodKey, done, equipment.canBeInspected(cycle), ChecklistTemplateResponse.detail(template));
    }

    // 점검 결과 저장
    @Transactional
    public InspectionResponse inspect(LoginUser loginUser, Long equipmentId, InspectionRequest request) {
        // 볼 수 없는 장비면 404 (협력사는 자기 회사 장비만)
        Equipment equipment = findVisible(loginUser, equipmentId);
        // 점검표 확인
        ChecklistTemplate template = templateRepository.findById(request.templateId())
                .orElseThrow(() -> new CustomException(ErrorCode.TEMPLATE_NOT_FOUND));
        // 이 장비 종류용 장비 점검표가 아니면 400
        if (template.getTarget() != InspectionTarget.EQUIPMENT
                || !template.getEquipmentType().getId().equals(equipment.getType().getId())) {
            throw new CustomException(ErrorCode.TEMPLATE_MISMATCH);
        }
        // 점검하는 사이에 점검표가 사용 중지됐으면 409 (새 점검표로 다시 점검해야 함)
        if (!template.isActive()) {
            throw new CustomException(ErrorCode.TEMPLATE_INACTIVE);
        }
        InspectionCycle cycle = template.getCycle();
        // 반입 점검은 원청(관리자·점검자)만 (장비를 현장에 들일지 원청이 판단)
        if (cycle == InspectionCycle.ENTRY && loginUser.role() == Role.CONTRACTOR) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        // 지금 상태에서 할 수 있는 점검인지 (반입 점검은 반입 대기, 정기 점검은 사용 가능 장비만)
        if (!equipment.canBeInspected(cycle)) {
            throw new CustomException(ErrorCode.EQUIPMENT_NOT_INSPECTABLE);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        // 이미 이번 기간에 점검했으면 409 (동시에 저장하는 경우는 아래 DB 유니크 제약이 막음)
        if (inspectionRepository.existsByEquipmentIdAndCycleAndPeriodKey(
                equipmentId, cycle, PeriodKey.of(cycle, now.toLocalDate()))) {
            throw new CustomException(ErrorCode.DUPLICATE_INSPECTION);
        }

        // 항목별 입력을 엔티티 입력으로 바꿈 (사진은 본인이 올린 것만)
        List<Inspection.AnswerInput> inputs = request.answers().stream()
                .map(a -> new Inspection.AnswerInput(a.seq(), a.ok(), a.note(), findOwnPhoto(loginUser, a.photoFileId())))
                .toList();
        // 점검 기록 생성 (모든 항목 답변·불량 사유 검사는 엔티티가 함)
        User inspector = userRepository.getReferenceById(loginUser.id());
        Inspection inspection = Inspection.ofEquipment(equipment, template, inspector, now, inputs, request.memo());

        // 결과를 장비 상태에 반영
        applyResult(equipment, cycle, inspection.getResult());
        // 상태가 안 바뀌어도 장비 버전을 올림: 같은 장비에 점검 두 건이 동시에 들어오면 늦은 쪽이 409(CONCURRENT_UPDATE)
        entityManager.lock(equipment, LockModeType.OPTIMISTIC_FORCE_INCREMENT);

        try {
            // 바로 DB에 반영해서 제약 조건 위반을 여기서 잡음
            inspectionRepository.saveAndFlush(inspection);
        } catch (DataIntegrityViolationException e) {
            // 사전 확인을 통과했지만 그사이 다른 사람이 같은 기간 점검을 저장함
            throw new CustomException(ErrorCode.DUPLICATE_INSPECTION);
        }
        // 불량 항목마다 조치 요청을 만들어 장비를 반입한 회사에 배정
        requestActions(inspection, equipment, inspector, now);
        return InspectionResponse.detail(inspection);
    }

    // 장비의 점검 이력 (최신순)
    public List<InspectionResponse> history(LoginUser loginUser, Long equipmentId) {
        // 볼 수 없는 장비면 404
        findVisible(loginUser, equipmentId);
        return inspectionRepository.findHistory(equipmentId).stream().map(InspectionResponse::summary).toList();
    }

    // 점검 기록 상세 (협력사가 다른 회사 장비 기록을 보면 404)
    public InspectionResponse get(LoginUser loginUser, Long inspectionId) {
        Inspection inspection = inspectionRepository.findDetail(inspectionId)
                .orElseThrow(() -> new CustomException(ErrorCode.INSPECTION_NOT_FOUND));
        // 구역 점검은 원청만, 장비 점검은 장비를 볼 수 있는 사람만 (아니면 없는 기록처럼 404)
        boolean visible = inspection.getEquipment() == null
                ? loginUser.role() != Role.CONTRACTOR
                : inspection.getEquipment().isVisibleTo(loginUser.role(), loginUser.companyId());
        if (!visible) {
            throw new CustomException(ErrorCode.INSPECTION_NOT_FOUND);
        }
        return InspectionResponse.detail(inspection);
    }

    // ===== 구역 점검 (9일 차) =====

    // 구역 점검 화면 정보: 주기에 맞는 사용 중 구역 점검표와 이번 기간 점검 여부
    public ZoneInspectionFormResponse getZoneForm(Long zoneId, InspectionCycle cycle) {
        Zone zone = findZone(zoneId);
        ChecklistTemplate template = templateRepository.findByTargetAndCycleAndActiveTrue(InspectionTarget.ZONE, cycle)
                .orElseThrow(() -> new CustomException(ErrorCode.NO_ACTIVE_ZONE_TEMPLATE));
        String periodKey = PeriodKey.of(cycle, LocalDate.now(clock));
        boolean done = inspectionRepository.existsByZoneIdAndCycleAndPeriodKey(zoneId, cycle, periodKey);
        return new ZoneInspectionFormResponse(zone.getId(), zone.getName(), zone.getSite().getName(), periodKey,
                done, ChecklistTemplateResponse.detail(template));
    }

    // 구역 점검 결과 저장 (원청만: 컨트롤러에서 역할 검사)
    @Transactional
    public InspectionResponse inspectZone(LoginUser loginUser, Long zoneId, InspectionRequest request) {
        Zone zone = findZone(zoneId);
        ChecklistTemplate template = templateRepository.findById(request.templateId())
                .orElseThrow(() -> new CustomException(ErrorCode.TEMPLATE_NOT_FOUND));
        // 구역 점검표가 아니면 400 (장비 점검표로 구역을 점검할 수 없음)
        if (template.getTarget() != InspectionTarget.ZONE) {
            throw new CustomException(ErrorCode.TEMPLATE_MISMATCH);
        }
        // 점검하는 사이에 점검표가 사용 중지됐으면 409
        if (!template.isActive()) {
            throw new CustomException(ErrorCode.TEMPLATE_INACTIVE);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        InspectionCycle cycle = template.getCycle();
        // 이미 이번 기간에 점검했으면 409 (동시 저장은 DB 유니크 제약 uk_inspections_zone_period가 막음)
        if (inspectionRepository.existsByZoneIdAndCycleAndPeriodKey(zoneId, cycle,
                PeriodKey.of(cycle, now.toLocalDate()))) {
            throw new CustomException(ErrorCode.DUPLICATE_INSPECTION);
        }
        List<Inspection.AnswerInput> inputs = request.answers().stream()
                .map(a -> new Inspection.AnswerInput(a.seq(), a.ok(), a.note(), findOwnPhoto(loginUser, a.photoFileId())))
                .toList();
        User inspector = userRepository.getReferenceById(loginUser.id());
        // 항목 답 검사·결과 계산은 장비 점검과 같은 엔티티 규칙을 사용
        Inspection inspection = Inspection.ofZone(zone, template, inspector, now, inputs, request.memo());
        try {
            inspectionRepository.saveAndFlush(inspection);
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ErrorCode.DUPLICATE_INSPECTION);
        }
        // 구역 불량은 조치 요청을 자동으로 만들지 않음 (조치는 장비를 반입한 회사에 배정하는 구조라서, 구역은 원청이 직접 처리)
        return InspectionResponse.detail(inspection);
    }

    // 구역의 점검 이력 (최신순)
    public List<InspectionResponse> zoneHistory(Long zoneId) {
        findZone(zoneId);
        return inspectionRepository.findZoneHistory(zoneId).stream().map(InspectionResponse::summary).toList();
    }

    // 구역 찾기 (없으면 404)
    private Zone findZone(Long zoneId) {
        return zoneRepository.findById(zoneId).orElseThrow(() -> new CustomException(ErrorCode.ZONE_NOT_FOUND));
    }

    // 로그인 사용자가 볼 수 있는 장비 찾기 (없거나 협력사가 다른 회사 장비면 404)
    private Equipment findVisible(LoginUser loginUser, Long equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND));
        if (!equipment.isVisibleTo(loginUser.role(), loginUser.companyId())) {
            throw new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }
        return equipment;
    }

    // 불량 항목마다 조치 요청과 생성 이력 저장 (기한은 점검일 + 기본 일수)
    private void requestActions(Inspection inspection, Equipment equipment, User inspector, LocalDateTime now) {
        for (InspectionAnswer answer : inspection.getAnswers()) {
            if (answer.isOk()) {
                continue;
            }
            CorrectiveAction action = actionRepository.save(CorrectiveAction.request(
                    answer, equipment, now.toLocalDate().plusDays(actionDueDays), now));
            historyRepository.save(action.createdHistory(inspector, now));
        }
    }

    // 점검 결과에 따른 장비 상태 변경
    private void applyResult(Equipment equipment, InspectionCycle cycle, InspectionResult result) {
        if (result == InspectionResult.FAIL) {
            // 불량이 있으면 사용 중지 (조치가 끝나야 다시 사용 가능)
            equipment.changeStatus(EquipmentStatus.SUSPENDED);
        } else if (cycle == InspectionCycle.ENTRY) {
            // 반입 점검 합격이면 사용 가능
            equipment.changeStatus(EquipmentStatus.AVAILABLE);
        }
        // 정기 점검 합격이면 상태 그대로
    }

    // 사진 ID가 있으면 본인이 올린 사진인지 확인 (없거나 남의 사진이면 400)
    private StoredFile findOwnPhoto(LoginUser loginUser, Long photoFileId) {
        if (photoFileId == null) {
            return null;
        }
        return fileRepository.findByIdAndUserId(photoFileId, loginUser.id())
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_PHOTO));
    }
}
