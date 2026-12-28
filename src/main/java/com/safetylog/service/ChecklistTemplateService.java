package com.safetylog.service;

import com.safetylog.dto.ChecklistTemplateRequest;
import com.safetylog.dto.ChecklistTemplateResponse;
import com.safetylog.entity.ChecklistTemplate;
import com.safetylog.entity.EquipmentType;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.entity.InspectionTarget;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.ChecklistTemplateRepository;
import com.safetylog.repository.EquipmentTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 점검표 관리 (항목은 수정하지 않고, 바꿀 때는 이전 것을 사용 중지하고 새로 만듦)
@Service
@Transactional(readOnly = true)
public class ChecklistTemplateService {

    // 점검표 저장소
    private final ChecklistTemplateRepository templateRepository;
    // 장비 종류 저장소
    private final EquipmentTypeRepository typeRepository;

    public ChecklistTemplateService(ChecklistTemplateRepository templateRepository,
                                    EquipmentTypeRepository typeRepository) {
        this.templateRepository = templateRepository;
        this.typeRepository = typeRepository;
    }

    // 점검표 등록
    @Transactional
    public ChecklistTemplateResponse create(ChecklistTemplateRequest request) {
        // 장비 종류 ID가 오면 실제로 있는지 확인 (없으면 404)
        EquipmentType type = null;
        if (request.equipmentTypeId() != null) {
            type = typeRepository.findById(request.equipmentTypeId())
                    .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_TYPE_NOT_FOUND));
        }
        // 장비 점검표는 같은 종류·주기에 사용 중인 것이 하나만 있어야 함 (QR 점검 때 열 점검표를 하나로 정하기 위해)
        if (request.target() == InspectionTarget.EQUIPMENT && type != null
                && templateRepository.existsByEquipmentTypeIdAndCycleAndActiveTrue(type.getId(), request.cycle())) {
            throw new CustomException(ErrorCode.DUPLICATE_ACTIVE_TEMPLATE);
        }
        // 구역 점검표도 주기마다 사용 중인 것이 하나만 (구역 점검 화면에서 열 점검표를 하나로 정하기 위해)
        if (request.target() == InspectionTarget.ZONE
                && templateRepository.existsByTargetAndCycleAndActiveTrue(InspectionTarget.ZONE, request.cycle())) {
            throw new CustomException(ErrorCode.DUPLICATE_ACTIVE_ZONE_TEMPLATE);
        }
        // 대상·종류·주기·항목 규칙 검사와 생성은 엔티티가 함 (규칙 위반이면 400)
        List<String> items = request.items().stream().map(String::trim).toList();
        ChecklistTemplate template = ChecklistTemplate.create(
                request.name().trim(), request.target(), type, request.cycle(), items);
        return ChecklistTemplateResponse.detail(templateRepository.save(template));
    }

    // 점검표 목록 (조건이 null이면 전체)
    public List<ChecklistTemplateResponse> search(InspectionTarget target, InspectionCycle cycle, Boolean active) {
        return templateRepository.search(target, cycle, active).stream()
                .map(ChecklistTemplateResponse::summary).toList();
    }

    // 점검표 상세 (항목 포함)
    public ChecklistTemplateResponse get(Long id) {
        return ChecklistTemplateResponse.detail(find(id));
    }

    // 사용 중지 (이미 중지된 것을 다시 중지해도 그대로)
    @Transactional
    public ChecklistTemplateResponse deactivate(Long id) {
        ChecklistTemplate template = find(id);
        template.deactivate();
        return ChecklistTemplateResponse.summary(template);
    }

    // 점검표 조회 (없으면 404)
    private ChecklistTemplate find(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.TEMPLATE_NOT_FOUND));
    }
}
