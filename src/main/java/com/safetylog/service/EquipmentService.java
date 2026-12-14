package com.safetylog.service;

import com.safetylog.dto.EquipmentRequest;
import com.safetylog.dto.EquipmentResponse;
import com.safetylog.dto.EquipmentTypeResponse;
import com.safetylog.dto.NameRequest;
import com.safetylog.entity.*;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.EquipmentRepository;
import com.safetylog.repository.EquipmentTypeRepository;
import com.safetylog.repository.SiteRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

// 장비 종류·장비 대장 관리
@Service
@Transactional(readOnly = true)
public class EquipmentService {

    // 장비 저장소
    private final EquipmentRepository equipmentRepository;
    // 장비 종류 저장소
    private final EquipmentTypeRepository typeRepository;
    // 사업장 저장소
    private final SiteRepository siteRepository;
    // 회사 저장소 (반입 회사)
    private final CompanyRepository companyRepository;

    public EquipmentService(EquipmentRepository equipmentRepository, EquipmentTypeRepository typeRepository,
                            SiteRepository siteRepository, CompanyRepository companyRepository) {
        this.equipmentRepository = equipmentRepository;
        this.typeRepository = typeRepository;
        this.siteRepository = siteRepository;
        this.companyRepository = companyRepository;
    }

    // 장비 종류 등록 (이름 중복이면 409)
    @Transactional
    public EquipmentTypeResponse createType(NameRequest request) {
        // 앞뒤 공백 제거한 이름
        String name = request.name().trim();
        if (typeRepository.existsByName(name)) {
            throw new CustomException(ErrorCode.DUPLICATE_NAME);
        }
        return EquipmentTypeResponse.from(typeRepository.save(new EquipmentType(name)));
    }

    // 장비 종류 목록
    public List<EquipmentTypeResponse> listTypes() {
        return typeRepository.findAllByOrderByNameAsc().stream().map(EquipmentTypeResponse::from).toList();
    }

    // 장비 등록: 반입 대기 상태로 시작
    @Transactional
    public EquipmentResponse register(EquipmentRequest request) {
        // 관리번호는 대문자로 통일 (fl-001과 FL-001을 같은 번호로 취급)
        String manageNo = request.manageNo().trim().toUpperCase(Locale.ROOT);
        // 관리번호 중복 확인 (DB 유니크 제약으로도 한 번 더 막힘)
        if (equipmentRepository.existsByManageNo(manageNo)) {
            throw new CustomException(ErrorCode.DUPLICATE_MANAGE_NO);
        }
        // 사업장·종류·반입 회사가 실제로 있는지 확인 (없으면 각각 404)
        Site site = siteRepository.findById(request.siteId())
                .orElseThrow(() -> new CustomException(ErrorCode.SITE_NOT_FOUND));
        EquipmentType type = typeRepository.findById(request.typeId())
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_TYPE_NOT_FOUND));
        Company owner = companyRepository.findById(request.ownerCompanyId())
                .orElseThrow(() -> new CustomException(ErrorCode.COMPANY_NOT_FOUND));
        // 저장
        Equipment equipment = equipmentRepository.save(
                new Equipment(site, type, manageNo, request.model(), owner, request.legalInspectionDue()));
        return EquipmentResponse.from(equipment);
    }

    // 장비 목록: 협력사 담당자는 자기 회사가 반입한 장비만 보임
    public List<EquipmentResponse> search(LoginUser loginUser, Long siteId, EquipmentStatus status, Long typeId) {
        // 협력사면 회사 조건을 강제로 넣음 (요청 값으로 바꿀 수 없게 토큰의 회사 ID 사용)
        Long ownerCompanyId = loginUser.role() == Role.CONTRACTOR ? loginUser.companyId() : null;
        return equipmentRepository.search(siteId, status, typeId, ownerCompanyId).stream()
                .map(EquipmentResponse::from).toList();
    }

    // 장비 상세: 협력사가 다른 회사 장비를 조회하면 404 (존재 여부도 숨김)
    public EquipmentResponse get(LoginUser loginUser, Long id) {
        return EquipmentResponse.from(findVisible(loginUser, id));
    }

    // 반출: 상태 규칙에 따라 REMOVED로 (이미 반출이면 409)
    @Transactional
    public EquipmentResponse remove(Long id) {
        // 관리자만 호출하므로 회사 조건 없이 조회
        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND));
        // 상태 변경 규칙 검사는 엔티티가 함
        equipment.changeStatus(EquipmentStatus.REMOVED);
        return EquipmentResponse.from(equipment);
    }

    // 로그인 사용자가 볼 수 있는 장비만 찾기
    private Equipment findVisible(LoginUser loginUser, Long id) {
        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND));
        // 협력사 담당자인데 다른 회사 장비면 없는 것처럼 404
        if (loginUser.role() == Role.CONTRACTOR
                && !equipment.getOwnerCompany().getId().equals(loginUser.companyId())) {
            throw new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }
        return equipment;
    }
}
