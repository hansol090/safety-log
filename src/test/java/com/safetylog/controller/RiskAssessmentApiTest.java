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

    @Test
    @DisplayName("협력사는 위험성평가를 작성할 수 없다 (403)")
    void partnerCannotCreate() throws Exception {
        postJson(partnerToken, body(ITEMS)).andExpect(status().isForbidden());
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
