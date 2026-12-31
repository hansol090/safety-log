package com.safetylog.service;

import com.safetylog.dto.EquipmentApplyRequest;
import com.safetylog.dto.EquipmentApprovalResponse;
import com.safetylog.dto.EquipmentRequest;
import com.safetylog.dto.EquipmentResponse;
import com.safetylog.dto.EquipmentTypeResponse;
import com.safetylog.dto.NameRequest;
import com.safetylog.entity.*;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.EquipmentApprovalRepository;
import com.safetylog.repository.EquipmentRepository;
import com.safetylog.repository.EquipmentTypeRepository;
import com.safetylog.repository.SiteRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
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
    // 승인 이력 저장소
    private final EquipmentApprovalRepository approvalRepository;
    // 사용자 저장소 (이력에 처리한 사람 기록)
    private final UserRepository userRepository;
    // 서버 시계
    private final Clock clock;

    public EquipmentService(EquipmentRepository equipmentRepository, EquipmentTypeRepository typeRepository,
                            SiteRepository siteRepository, CompanyRepository companyRepository,
                            EquipmentApprovalRepository approvalRepository, UserRepository userRepository,
                            Clock clock) {
        this.equipmentRepository = equipmentRepository;
        this.typeRepository = typeRepository;
        this.siteRepository = siteRepository;
        this.companyRepository = companyRepository;
        this.approvalRepository = approvalRepository;
        this.userRepository = userRepository;
        this.clock = clock;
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

    // 원청 직접 등록: 승인 절차 없이 바로 반입 대기
    @Transactional
    public EquipmentResponse register(LoginUser loginUser, EquipmentRequest request) {
        String manageNo = normalize(request.manageNo());
        // 관리번호 중복 확인 (DB 유니크 제약으로도 한 번 더 막힘)
        if (equipmentRepository.existsByManageNo(manageNo)) {
            throw new CustomException(ErrorCode.DUPLICATE_MANAGE_NO);
        }
        // 반입 회사가 실제로 있는지 확인 (없으면 404)
        Company owner = companyRepository.findById(request.ownerCompanyId())
                .orElseThrow(() -> new CustomException(ErrorCode.COMPANY_NOT_FOUND));
        // 저장하고 "직접 등록" 이력 남김
        Equipment equipment = equipmentRepository.save(new Equipment(findSite(request.siteId()),
                findType(request.typeId()), manageNo, request.model(), owner, request.legalInspectionDue()));
        approvalRepository.save(equipment.log(EquipmentApprovalAction.REGISTERED, null, currentUser(loginUser), now()));
        return EquipmentResponse.from(equipment);
    }

    // 협력사 등록 신청: 반입 회사는 토큰의 회사로 고정, 승인 대기로 시작
    @Transactional
    public EquipmentResponse apply(LoginUser loginUser, EquipmentApplyRequest request) {
        String manageNo = normalize(request.manageNo());
        if (equipmentRepository.existsByManageNo(manageNo)) {
            throw new CustomException(ErrorCode.DUPLICATE_MANAGE_NO);
        }
        // 요청 값이 아니라 토큰의 회사 ID를 써서 다른 회사 이름으로 신청할 수 없게 함
        Company owner = companyRepository.findById(loginUser.companyId())
                .orElseThrow(() -> new CustomException(ErrorCode.COMPANY_NOT_FOUND));
        Equipment equipment = equipmentRepository.save(Equipment.requested(findSite(request.siteId()),
                findType(request.typeId()), manageNo, request.model(), owner, request.legalInspectionDue()));
        approvalRepository.save(equipment.log(EquipmentApprovalAction.REQUESTED, null, currentUser(loginUser), now()));
        return EquipmentResponse.from(equipment);
    }

    // 반려된 신청을 고쳐서 다시 신청 (자기 회사 장비만, 반려 상태가 아니면 409)
    @Transactional
    public EquipmentResponse resubmit(LoginUser loginUser, Long id, EquipmentApplyRequest request) {
        Equipment equipment = findVisible(loginUser, id);
        String manageNo = normalize(request.manageNo());
        // 자기 자신을 뺀 다른 장비와 관리번호가 겹치면 409
        if (equipmentRepository.existsByManageNoAndIdNot(manageNo, id)) {
            throw new CustomException(ErrorCode.DUPLICATE_MANAGE_NO);
        }
        approvalRepository.save(equipment.resubmit(findSite(request.siteId()), findType(request.typeId()),
                manageNo, request.model(), request.legalInspectionDue(), currentUser(loginUser), now()));
        return EquipmentResponse.from(equipment);
    }

    // 원청 승인: 반입 대기로 바뀌고 QR이 발급됨
    @Transactional
    public EquipmentResponse approve(LoginUser loginUser, Long id) {
        Equipment equipment = findById(id);
        approvalRepository.save(equipment.approve(currentUser(loginUser), now()));
        return EquipmentResponse.from(equipment);
    }

    // 원청 반려: 사유 필수
    @Transactional
    public EquipmentResponse reject(LoginUser loginUser, Long id, String reason) {
        Equipment equipment = findById(id);
        approvalRepository.save(equipment.reject(reason, currentUser(loginUser), now()));
        return EquipmentResponse.from(equipment);
    }

    // 승인 이력 (협력사는 자기 회사 장비만)
    public List<EquipmentApprovalResponse> approvals(LoginUser loginUser, Long id) {
        findVisible(loginUser, id);
        return approvalRepository.findByEquipmentId(id).stream().map(EquipmentApprovalResponse::from).toList();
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
        Equipment equipment = findById(id);
        // 상태 변경 규칙 검사는 엔티티가 함
        equipment.changeStatus(EquipmentStatus.REMOVED);
        return EquipmentResponse.from(equipment);
    }

    // 로그인 사용자가 볼 수 있는 장비만 찾기
    private Equipment findVisible(LoginUser loginUser, Long id) {
        Equipment equipment = equipmentRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND));
        // 협력사 담당자인데 다른 회사 장비면 없는 것처럼 404
        if (!equipment.isVisibleTo(loginUser.role(), loginUser.companyId())) {
            throw new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND);
        }
        return equipment;
    }

    // 원청용 조회 (회사 조건 없음, 없으면 404)
    private Equipment findById(Long id) {
        return equipmentRepository.findById(id)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_NOT_FOUND));
    }

    // 사업장 찾기 (없으면 404)
    private Site findSite(Long siteId) {
        return siteRepository.findById(siteId).orElseThrow(() -> new CustomException(ErrorCode.SITE_NOT_FOUND));
    }

    // 장비 종류 찾기 (없으면 404)
    private EquipmentType findType(Long typeId) {
        return typeRepository.findById(typeId)
                .orElseThrow(() -> new CustomException(ErrorCode.EQUIPMENT_TYPE_NOT_FOUND));
    }

    // 관리번호는 앞뒤 공백을 빼고 대문자로 통일 (fl-001과 FL-001을 같은 번호로 취급)
    private String normalize(String manageNo) {
        return manageNo.trim().toUpperCase(Locale.ROOT);
    }

    // 로그인 사용자 엔티티 참조 (조회 없이 ID만)
    private User currentUser(LoginUser loginUser) {
        return userRepository.getReferenceById(loginUser.id());
    }

    // 현재 시각 (서버 시계)
    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
