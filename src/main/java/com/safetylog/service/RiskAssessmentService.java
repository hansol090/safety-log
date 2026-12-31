package com.safetylog.service;

import com.safetylog.dto.RiskAssessmentRequest;
import com.safetylog.dto.RiskAssessmentResponse;
import com.safetylog.entity.RiskAssessment;
import com.safetylog.entity.RiskItem;
import com.safetylog.entity.RiskStatus;
import com.safetylog.entity.Role;
import com.safetylog.entity.Site;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.RiskAssessmentRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

// 위험성평가: 작성(누구나, 협력사는 원청 승인 필요), 승인·반려(원청), 조회(승인된 것은 누구나)
@Service
@Transactional(readOnly = true)
public class RiskAssessmentService {

    // 위험성평가 저장소
    private final RiskAssessmentRepository assessmentRepository;
    // 사업장·구역 찾기
    private final SiteZoneFinder siteZoneFinder;
    // 사용자 저장소 (평가자 연결)
    private final UserRepository userRepository;
    // 회사 저장소 (작성 회사 연결)
    private final CompanyRepository companyRepository;
    // 서버 시계
    private final Clock clock;

    public RiskAssessmentService(RiskAssessmentRepository assessmentRepository, SiteZoneFinder siteZoneFinder,
                                 UserRepository userRepository, CompanyRepository companyRepository, Clock clock) {
        this.assessmentRepository = assessmentRepository;
        this.siteZoneFinder = siteZoneFinder;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.clock = clock;
    }

    // 평가 작성: 원청이 쓰면 바로 승인, 협력사가 쓰면 승인 대기 (점수·등급 계산과 대책 규칙 검사는 엔티티가 함)
    @Transactional
    public RiskAssessmentResponse create(LoginUser loginUser, RiskAssessmentRequest request) {
        Site site = siteZoneFinder.site(request.siteId());
        boolean byPrime = loginUser.role() != Role.CONTRACTOR;
        // 작성 회사는 요청 값이 아니라 토큰의 회사
        RiskAssessment assessment = RiskAssessment.create(site, siteZoneFinder.zoneInSite(request.zoneId(), site),
                request.title(), userRepository.getReferenceById(loginUser.id()),
                companyRepository.getReferenceById(loginUser.companyId()), byPrime, now(), inputs(request));
        return RiskAssessmentResponse.detail(assessmentRepository.save(assessment));
    }

    // 반려되었거나 승인 대기인 평가를 고쳐서 다시 제출 (작성 회사만, 승인된 평가는 409)
    @Transactional
    public RiskAssessmentResponse resubmit(LoginUser loginUser, Long id, RiskAssessmentRequest request) {
        RiskAssessment assessment = findDetail(id);
        // 다른 회사 평가는 고칠 수 없음 (볼 수 없는 평가는 404, 보이지만 남의 것이면 403)
        if (!assessment.isVisibleTo(loginUser.role(), loginUser.companyId())) {
            throw new CustomException(ErrorCode.RISK_ASSESSMENT_NOT_FOUND);
        }
        if (!assessment.getCompany().getId().equals(loginUser.companyId())) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        Site site = siteZoneFinder.site(request.siteId());
        // 새 항목이 규칙에 어긋나 400이 나면 트랜잭션이 되돌려져서, 지운 기존 항목도 그대로 남음
        List<RiskItem.Input> inputs = inputs(request);
        // 기존 항목을 지우고 DB에 먼저 반영 (같은 순번으로 다시 넣을 때 유니크 제약 충돌 방지)
        assessment.clearItemsForEdit();
        assessmentRepository.flush();
        assessment.resubmit(site, siteZoneFinder.zoneInSite(request.zoneId(), site), request.title(), inputs, now());
        assessmentRepository.flush();
        return RiskAssessmentResponse.detail(assessment);
    }

    // 원청 승인 (승인 대기가 아니면 409)
    @Transactional
    public RiskAssessmentResponse approve(LoginUser loginUser, Long id) {
        RiskAssessment assessment = findDetail(id);
        assessment.approve(userRepository.getReferenceById(loginUser.id()), now());
        return RiskAssessmentResponse.detail(assessment);
    }

    // 원청 반려 (의견 필수)
    @Transactional
    public RiskAssessmentResponse reject(LoginUser loginUser, Long id, String comment) {
        RiskAssessment assessment = findDetail(id);
        assessment.reject(comment, userRepository.getReferenceById(loginUser.id()), now());
        return RiskAssessmentResponse.detail(assessment);
    }

    // 평가 목록 (사업장·상태로 거르기, 협력사는 승인된 것 + 자기 회사 것)
    public List<RiskAssessmentResponse> search(LoginUser loginUser, Long siteId, RiskStatus status) {
        Long companyId = loginUser.role() == Role.CONTRACTOR ? loginUser.companyId() : null;
        return assessmentRepository.search(siteId, status, companyId, RiskStatus.APPROVED).stream()
                .map(RiskAssessmentResponse::summary).toList();
    }

    // 평가 상세 (항목 포함, 협력사가 다른 회사의 승인 전 평가를 보면 404)
    public RiskAssessmentResponse get(LoginUser loginUser, Long id) {
        RiskAssessment assessment = findDetail(id);
        if (!assessment.isVisibleTo(loginUser.role(), loginUser.companyId())) {
            throw new CustomException(ErrorCode.RISK_ASSESSMENT_NOT_FOUND);
        }
        return RiskAssessmentResponse.detail(assessment);
    }

    // 평가 찾기 (없으면 404)
    private RiskAssessment findDetail(Long id) {
        return assessmentRepository.findDetail(id)
                .orElseThrow(() -> new CustomException(ErrorCode.RISK_ASSESSMENT_NOT_FOUND));
    }

    // 요청 항목 → 엔티티 입력값
    private List<RiskItem.Input> inputs(RiskAssessmentRequest request) {
        return request.items().stream()
                .map(i -> new RiskItem.Input(i.task(), i.hazard(), i.frequency(), i.severity(), i.measure(),
                        i.residualFrequency(), i.residualSeverity()))
                .toList();
    }

    // 현재 시각 (서버 시계)
    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
