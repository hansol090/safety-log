package com.safetylog.controller;

import com.safetylog.entity.*;
import com.safetylog.repository.*;
import com.safetylog.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 대시보드 API 테스트: 점검 진행률, 장비·조치 현황, 기한 지난 조치, 오늘 TBM, 높은 위험 평가, 회사별 범위
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DashboardApiTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SiteRepository siteRepository;
    @Autowired
    private EquipmentTypeRepository typeRepository;
    @Autowired
    private EquipmentRepository equipmentRepository;
    @Autowired
    private ChecklistTemplateRepository templateRepository;
    @Autowired
    private InspectionRepository inspectionRepository;
    @Autowired
    private CorrectiveActionRepository actionRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private Clock clock;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;
    // 역할별 토큰
    private String inspectorToken;
    private String partnerToken;
    private String otherPartnerToken;
    // 사업장 ID
    private Long siteId;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company other = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        User inspector = userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime));
        inspectorToken = jwtService.generateToken(inspector);
        partnerToken = jwtService.generateToken(
                userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner)));
        otherPartnerToken = jwtService.generateToken(
                userRepository.save(new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, other)));

        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        siteId = site.getId();
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        EquipmentType crane = typeRepository.save(new EquipmentType("크레인"));
        // 지게차만 일일(항목 2개)·주간(항목 1개) 점검표가 있음, 크레인은 점검표 없음
        ChecklistTemplate daily = templateRepository.save(ChecklistTemplate.create("지게차 일일",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.DAILY, List.of("브레이크", "경음기")));
        templateRepository.save(ChecklistTemplate.create("지게차 주간",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.WEEKLY, List.of("포크 균열")));

        // 장비 5대
        available(new Equipment(site, forklift, "FL-001", null, partner, null));   // 협력사, 오늘 미점검
        Equipment fl2 = available(new Equipment(site, forklift, "FL-002", null, partner, null));   // 협력사, 오늘 점검 완료
        available(new Equipment(site, crane, "CR-001", null, other, null));                         // 다른 협력사, 점검표 없음
        Equipment fl3 = new Equipment(site, forklift, "FL-003", null, other, null);                // 다른 협력사, 사용 중지
        fl3.changeStatus(EquipmentStatus.SUSPENDED);
        equipmentRepository.save(fl3);
        equipmentRepository.save(new Equipment(site, forklift, "FL-004", null, partner, null));    // 협력사, 반입 대기

        // 오늘 FL-002 일일 점검 (API로, 모두 양호)
        postJson("/api/equipment/" + fl2.getId() + "/inspections", inspectorToken,
                "{\"templateId\":" + daily.getId() + ",\"answers\":[{\"seq\":1,\"ok\":true},{\"seq\":2,\"ok\":true}]}")
                .andExpect(status().isCreated());

        // 10일 전 FL-003 점검에서 불량 → 기한이 7일 지난 조치 (API는 항상 오늘 날짜라 직접 저장)
        LocalDateTime tenDaysAgo = LocalDateTime.now(clock).minusDays(10);
        Inspection old = inspectionRepository.save(Inspection.ofEquipment(fl3, daily, inspector, tenDaysAgo,
                List.of(new Inspection.AnswerInput(1, false, "브레이크 밀림", null),
                        new Inspection.AnswerInput(2, true, null, null)), null));
        actionRepository.save(CorrectiveAction.request(old.getAnswers().get(0), fl3,
                LocalDate.now(clock).minusDays(7), tenDaysAgo));

        // 오늘 TBM (협력사, 참석 2명)
        postJson("/api/tbm", partnerToken, "{\"siteId\":" + siteId + ",\"workContent\":\"지게차 상하차\","
                + "\"hazards\":\"후진 충돌: 유도자 배치\",\"attendees\":[{\"name\":\"김작업\",\"companyName\":\"가상 장비임대\"},"
                + "{\"name\":\"이작업\",\"companyName\":\"가상 장비임대\"}]}")
                .andExpect(status().isCreated());

        // 위험성평가 2건: 높음 항목 1개 있는 평가, 모두 낮음인 평가
        postJson("/api/risk-assessments", inspectorToken, "{\"siteId\":" + siteId + ",\"title\":\"상하차 평가\",\"items\":["
                + "{\"task\":\"상하차\",\"hazard\":\"보행자 충돌\",\"frequency\":3,\"severity\":3,"
                + "\"measure\":\"유도자 배치\",\"residualFrequency\":1,\"residualSeverity\":3},"
                + "{\"task\":\"운반\",\"hazard\":\"요통\",\"frequency\":1,\"severity\":2}]}")
                .andExpect(status().isCreated());
        postJson("/api/risk-assessments", inspectorToken, "{\"siteId\":" + siteId + ",\"title\":\"사무 평가\",\"items\":["
                + "{\"task\":\"문서 작업\",\"hazard\":\"눈 피로\",\"frequency\":1,\"severity\":1}]}")
                .andExpect(status().isCreated());
    }

    // 사용 가능 상태로 바꿔 저장 (테스트 준비용)
    private Equipment available(Equipment equipment) {
        equipment.changeStatus(EquipmentStatus.AVAILABLE);
        return equipmentRepository.save(equipment);
    }

    // 토큰을 붙여 JSON POST
    private ResultActions postJson(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 대시보드 조회
    private ResultActions dashboard(String token) throws Exception {
        return mockMvc.perform(get("/api/dashboard?siteId=" + siteId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("원청은 전체 현황을 본다: 점검 진행률, 장비 상태, 기한 지난 조치, 오늘 TBM, 높은 위험 평가")
    void primeSeesEverything() throws Exception {
        dashboard(inspectorToken)
                .andExpect(jsonPath("$.date").value(LocalDate.now(clock).toString()))
                // 일일: 대상 2대(FL-001, FL-002), 완료 1대, 미점검 FL-001
                .andExpect(jsonPath("$.inspections[0].cycle").value("DAILY"))
                .andExpect(jsonPath("$.inspections[0].targetCount").value(2))
                .andExpect(jsonPath("$.inspections[0].doneCount").value(1))
                .andExpect(jsonPath("$.inspections[0].missing[0].manageNo").value("FL-001"))
                // 주간: 대상 2대, 완료 0대 / 월간: 점검표 없음 → 대상 0대
                .andExpect(jsonPath("$.inspections[1].targetCount").value(2))
                .andExpect(jsonPath("$.inspections[1].doneCount").value(0))
                .andExpect(jsonPath("$.inspections[2].targetCount").value(0))
                // 장비 상태
                .andExpect(jsonPath("$.equipmentStatus.AVAILABLE").value(3))
                .andExpect(jsonPath("$.equipmentStatus.SUSPENDED").value(1))
                .andExpect(jsonPath("$.equipmentStatus.PENDING_ENTRY").value(1))
                // 조치
                .andExpect(jsonPath("$.openActions.REQUESTED").value(1))
                .andExpect(jsonPath("$.openActions.DONE").value(0))
                .andExpect(jsonPath("$.overdueActions[0].manageNo").value("FL-003"))
                .andExpect(jsonPath("$.overdueActions[0].itemContent").value("브레이크"))
                .andExpect(jsonPath("$.overdueActions[0].daysOverdue").value(7))
                // 오늘 TBM
                .andExpect(jsonPath("$.tbm.count").value(1))
                .andExpect(jsonPath("$.tbm.attendeeCount").value(2))
                // 높은 위험 평가는 1건만 (모두 낮음인 평가는 제외)
                .andExpect(jsonPath("$.highRisks.length()").value(1))
                .andExpect(jsonPath("$.highRisks[0].title").value("상하차 평가"))
                .andExpect(jsonPath("$.highRisks[0].highCount").value(1));
    }

    @Test
    @DisplayName("협력사는 자기 회사 장비·조치·TBM 숫자만 본다")
    void contractorSeesOwnCompanyOnly() throws Exception {
        dashboard(partnerToken)
                .andExpect(jsonPath("$.inspections[0].targetCount").value(2))
                .andExpect(jsonPath("$.equipmentStatus.AVAILABLE").value(2))
                .andExpect(jsonPath("$.equipmentStatus.SUSPENDED").value(0))
                .andExpect(jsonPath("$.equipmentStatus.PENDING_ENTRY").value(1))
                .andExpect(jsonPath("$.openActions.REQUESTED").value(0))
                .andExpect(jsonPath("$.overdueActions.length()").value(0))
                .andExpect(jsonPath("$.tbm.count").value(1));
        dashboard(otherPartnerToken)
                .andExpect(jsonPath("$.inspections[0].targetCount").value(0))
                .andExpect(jsonPath("$.equipmentStatus.AVAILABLE").value(1))
                .andExpect(jsonPath("$.equipmentStatus.SUSPENDED").value(1))
                .andExpect(jsonPath("$.overdueActions[0].manageNo").value("FL-003"))
                .andExpect(jsonPath("$.tbm.count").value(0));
    }
}
