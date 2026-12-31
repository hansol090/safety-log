package com.safetylog.controller;

import com.safetylog.entity.*;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.SiteRepository;
import com.safetylog.repository.UserRepository;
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

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 위험성평가 API 테스트: 점수·등급 계산, 대책 규칙, 작성 권한
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RiskAssessmentApiTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SiteRepository siteRepository;
    @Autowired
    private JwtService jwtService;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;
    // 역할별 토큰
    private String inspectorToken;
    private String partnerToken;
    private String otherPartnerToken;
    // 사업장
    private Long siteId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 설비공사", CompanyType.CONTRACTOR));
        inspectorToken = jwtService.generateToken(
                userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime)));
        partnerToken = jwtService.generateToken(
                userRepository.save(new User("작업반장", "partner@test.com", "x", Role.CONTRACTOR, partner)));
        Company other = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        otherPartnerToken = jwtService.generateToken(
                userRepository.save(new User("다른 반장", "other@test.com", "x", Role.CONTRACTOR, other)));
        siteId = siteRepository.save(new Site(prime, "인천 1공장", null)).getId();
    }

    // 평가 요청 본문 (항목 JSON 배열을 그대로 받음)
    private String body(String itemsJson) {
        return "{\"siteId\":" + siteId + ",\"title\":\"조립 1라인 정기 위험성평가\",\"items\":" + itemsJson + "}";
    }

    // 토큰을 붙여 JSON POST
    private ResultActions postJson(String token, String json) throws Exception {
        return mockMvc.perform(post("/api/risk-assessments").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 정상 항목 3개 (낮음 1, 높음 1, 매우 높음 1)
    private static final String ITEMS = "["
            + "{\"task\":\"부품 운반\",\"hazard\":\"요통\",\"frequency\":1,\"severity\":2},"
            + "{\"task\":\"지게차 상하차\",\"hazard\":\"보행자 충돌\",\"frequency\":3,\"severity\":3,"
            + "\"measure\":\"유도자 배치\",\"residualFrequency\":1,\"residualSeverity\":3},"
            + "{\"task\":\"프레스 금형 교체\",\"hazard\":\"끼임\",\"frequency\":5,\"severity\":4,"
            + "\"measure\":\"전원 차단·잠금(LOTO)\",\"residualFrequency\":2,\"residualSeverity\":4}]";

    @Test
    @DisplayName("점수·등급이 계산되고, 목록에는 등급별 개수가 나온다")
    void createAndList() throws Exception {
        postJson(inspectorToken, body(ITEMS))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemCount").value(3))
                .andExpect(jsonPath("$.highCount").value(2))
                .andExpect(jsonPath("$.items[1].score").value(9))
                .andExpect(jsonPath("$.items[1].level").value("HIGH"))
                .andExpect(jsonPath("$.items[1].residualLevel").value("LOW"))
                .andExpect(jsonPath("$.items[2].level").value("VERY_HIGH"))
                .andExpect(jsonPath("$.items[2].residualScore").value(8));
        // 협력사도 조회는 가능 (작업자에게 공유하는 자료)
        mockMvc.perform(get("/api/risk-assessments?siteId=" + siteId).header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].assessorName").value("점검자"));
    }

    // 토큰을 붙여 GET
    private ResultActions getWith(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    // 토큰을 붙여 JSON POST (주소 지정)
    private ResultActions postTo(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 협력사가 평가를 제출하고 ID를 돌려줌
    private long submitByPartner() throws Exception {
        Number id = com.jayway.jsonpath.JsonPath.read(postJson(partnerToken, body(ITEMS))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    @Test
    @DisplayName("원청이 쓰면 바로 승인, 협력사가 쓰면 승인 대기이고 작성 회사가 기록된다")
    void statusByAuthor() throws Exception {
        postJson(inspectorToken, body(ITEMS))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedByName").value("점검자"));
        postJson(partnerToken, body(ITEMS))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.companyName").value("가상 설비공사"));
    }

    @Test
    @DisplayName("승인 전 평가는 작성 회사와 원청만 보고, 승인되면 다른 협력사도 본다")
    void visibility() throws Exception {
        long id = submitByPartner();
        // 다른 협력사: 목록에 없고 상세는 404
        getWith("/api/risk-assessments", otherPartnerToken).andExpect(jsonPath("$.length()").value(0));
        getWith("/api/risk-assessments/" + id, otherPartnerToken).andExpect(status().isNotFound());
        // 원청: 승인 대기 목록에 보임
        getWith("/api/risk-assessments?status=SUBMITTED", inspectorToken).andExpect(jsonPath("$.length()").value(1));
        // 대시보드: 승인 대기 1건, 승인 전이라 "높은 위험"에는 아직 안 나옴
        getWith("/api/dashboard", inspectorToken)
                .andExpect(jsonPath("$.riskReview.submitted").value(1))
                .andExpect(jsonPath("$.highRisks.length()").value(0));
        // 협력사는 승인할 수 없음 (403)
        postTo("/api/risk-assessments/" + id + "/approve", partnerToken, "{}").andExpect(status().isForbidden());
        // 원청 승인 후에는 다른 협력사도 봄
        postTo("/api/risk-assessments/" + id + "/approve", inspectorToken, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        getWith("/api/risk-assessments/" + id, otherPartnerToken).andExpect(status().isOk());
        // 두 번 승인하면 409
        postTo("/api/risk-assessments/" + id + "/approve", inspectorToken, "{}").andExpect(status().isConflict());
    }

    @Test
    @DisplayName("반려는 의견이 필수이고, 작성 회사가 고쳐서 다시 내면 승인 대기가 된다")
    void rejectAndResubmit() throws Exception {
        long id = submitByPartner();
        postTo("/api/risk-assessments/" + id + "/reject", inspectorToken, "{\"comment\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REJECT_REASON_REQUIRED"));
        postTo("/api/risk-assessments/" + id + "/reject", inspectorToken, "{\"comment\":\"끼임 대책 구체적으로\"}")
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewComment").value("끼임 대책 구체적으로"));
        // 항목 하나로 줄여서 다시 제출 (기존 항목은 지워지고 새로 1번부터)
        String fixed = "[{\"task\":\"프레스 금형 교체\",\"hazard\":\"끼임\",\"frequency\":5,\"severity\":4,"
                + "\"measure\":\"LOTO 후 양수 버튼 확인\",\"residualFrequency\":1,\"residualSeverity\":4}]";
        mockMvc.perform(put("/api/risk-assessments/" + id).header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(fixed)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.itemCount").value(1))
                .andExpect(jsonPath("$.items[0].seq").value(1))
                .andExpect(jsonPath("$.items[0].residualScore").value(4));
    }

    @Test
    @DisplayName("다른 회사 평가는 고칠 수 없고, 승인된 평가도 고칠 수 없다")
    void editRules() throws Exception {
        long id = submitByPartner();
        // 원청 계정이 협력사 평가를 고치려 하면 403
        mockMvc.perform(put("/api/risk-assessments/" + id).header("Authorization", "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(ITEMS)))
                .andExpect(status().isForbidden());
        postTo("/api/risk-assessments/" + id + "/approve", inspectorToken, "{}");
        // 승인 뒤에는 작성 회사도 고칠 수 없음 (409)
        mockMvc.perform(put("/api/risk-assessments/" + id).header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body(ITEMS)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RISK_NOT_EDITABLE"));
    }

    @Test
    @DisplayName("보통 이상인데 대책이 없거나, 대책 후 점수가 낮아지지 않거나, 범위를 벗어나면 400")
    void invalidItems() throws Exception {
        postJson(inspectorToken, body("[{\"task\":\"용접\",\"hazard\":\"화재\",\"frequency\":2,\"severity\":3}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RISK_MEASURE_REQUIRED"));
        postJson(inspectorToken, body("[{\"task\":\"용접\",\"hazard\":\"화재\",\"frequency\":2,\"severity\":3,"
                + "\"measure\":\"소화기 비치\",\"residualFrequency\":3,\"residualSeverity\":2}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESIDUAL_RISK"));
        postJson(inspectorToken, body("[{\"task\":\"용접\",\"hazard\":\"화재\",\"frequency\":6,\"severity\":1}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RISK_SCALE"));
    }
}
