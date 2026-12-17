package com.safetylog.service;

import com.safetylog.dto.RiskAssessmentRequest;
import com.safetylog.dto.RiskAssessmentResponse;
import com.safetylog.entity.RiskAssessment;
import com.safetylog.entity.RiskItem;
import com.safetylog.entity.Site;
import com.safetylog.exception.CustomException;
import com.safetylog.exception.ErrorCode;
import com.safetylog.repository.RiskAssessmentRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.security.LoginUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

// 위험성평가: 작성(원청), 조회(누구나: 작업자에게 공유하는 자료)
@Service
@Transactional(readOnly = true)
public class RiskAssessmentService {

    // 위험성평가 저장소
    private final RiskAssessmentRepository assessmentRepository;
    // 사업장·구역 찾기
    private final SiteZoneFinder siteZoneFinder;
    // 사용자 저장소 (평가자 연결)
    private final UserRepository userRepository;
    // 서버 시계
    private final Clock clock;

    public RiskAssessmentService(RiskAssessmentRepository assessmentRepository, SiteZoneFinder siteZoneFinder,
                                 UserRepository userRepository, Clock clock) {
        this.assessmentRepository = assessmentRepository;
        this.siteZoneFinder = siteZoneFinder;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    // 평가 작성 (점수·등급 계산과 대책 규칙 검사는 엔티티가 함)
    @Transactional
    public RiskAssessmentResponse create(LoginUser loginUser, RiskAssessmentRequest request) {
        Site site = siteZoneFinder.site(request.siteId());
        List<RiskItem.Input> inputs = request.items().stream()
                .map(i -> new RiskItem.Input(i.task(), i.hazard(), i.frequency(), i.severity(), i.measure(),
                        i.residualFrequency(), i.residualSeverity()))
                .toList();
        RiskAssessment assessment = RiskAssessment.create(site, siteZoneFinder.zoneInSite(request.zoneId(), site),
                request.title(), userRepository.getReferenceById(loginUser.id()), LocalDateTime.now(clock), inputs);
        return RiskAssessmentResponse.detail(assessmentRepository.save(assessment));
    }

    // 평가 목록 (사업장별, 최신순)
    public List<RiskAssessmentResponse> search(Long siteId) {
        return assessmentRepository.search(siteId).stream().map(RiskAssessmentResponse::summary).toList();
    }

    // 평가 상세 (항목 포함)
    public RiskAssessmentResponse get(Long id) {
        return RiskAssessmentResponse.detail(assessmentRepository.findDetail(id)
                .orElseThrow(() -> new CustomException(ErrorCode.RISK_ASSESSMENT_NOT_FOUND)));
    }
}
