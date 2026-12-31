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

import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 구역 점검 API 테스트: 저장·상세, 같은 날 중복, 협력사 403, 점검표 종류 검사, 구역 점검표 중복
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ZoneInspectionApiTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SiteRepository siteRepository;
    @Autowired
    private ZoneRepository zoneRepository;
    @Autowired
    private EquipmentTypeRepository typeRepository;
    @Autowired
    private ChecklistTemplateRepository templateRepository;
    @Autowired
    private JwtService jwtService;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;
    // 역할별 토큰
    private String adminToken;
    private String inspectorToken;
    private String partnerToken;
    // 구역, 구역 일일 점검표, 장비 점검표 ID
    private Long zoneId;
    private Long zoneTemplateId;
    private Long equipmentTemplateId;
    // 협력사 회사 ID (구역 조치 할당용)
    private Long partnerId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        partnerId = partner.getId();
        adminToken = jwtService.generateToken(
                userRepository.save(new User("관리자", "admin@test.com", "x", Role.ADMIN, prime)));
        inspectorToken = jwtService.generateToken(
                userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime)));
        partnerToken = jwtService.generateToken(
                userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner)));

        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        zoneId = zoneRepository.save(new Zone(site, "자재 창고")).getId();
        zoneTemplateId = templateRepository.save(ChecklistTemplate.create("구역 일일", InspectionTarget.ZONE, null,
                InspectionCycle.DAILY, List.of("통로 확보", "소화기 위치"))).getId();
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        equipmentTemplateId = templateRepository.save(ChecklistTemplate.create("지게차 일일",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.DAILY, List.of("브레이크"))).getId();
    }

    // 토큰을 붙여 JSON POST
    private ResultActions postJson(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 구역 점검 요청 본문 (통로는 불량)
    private String zoneAnswers(Long templateId) {
        return "{\"templateId\":" + templateId + ",\"answers\":[{\"seq\":1,\"ok\":false,\"note\":\"통로에 자재 적치\"},"
                + "{\"seq\":2,\"ok\":true}]}";
    }

    @Test
    @DisplayName("점검자가 구역을 점검하면 저장되고, 상세에는 장비 대신 구역이 나온다")
    void inspectorInspectsZone() throws Exception {
        String body = postJson("/api/zones/" + zoneId + "/inspections", inspectorToken, zoneAnswers(zoneTemplateId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.zoneName").value("자재 창고"))
                .andExpect(jsonPath("$.result").value("FAIL"))
                .andExpect(jsonPath("$.equipmentId").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\":(\\d+).*", "$1");

        // 기존 점검 상세 API로도 구역 점검을 볼 수 있음
        mockMvc.perform(get("/api/inspections/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zoneId").value(zoneId))
                .andExpect(jsonPath("$.answers[0].note").value("통로에 자재 적치"));
        // 협력사는 구역 점검 기록을 볼 수 없음 (없는 기록처럼 404)
        mockMvc.perform(get("/api/inspections/" + id).header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isNotFound());
        // 점검 화면 정보에 오늘 점검 완료로 나옴
        mockMvc.perform(get("/api/zones/" + zoneId + "/inspection-form?cycle=DAILY")
                        .header("Authorization", "Bearer " + inspectorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true))
                .andExpect(jsonPath("$.template.id").value(zoneTemplateId));
    }

    @Test
    @DisplayName("같은 구역을 같은 날 두 번 점검하면 409")
    void rejectsDuplicateSameDay() throws Exception {
        postJson("/api/zones/" + zoneId + "/inspections", inspectorToken, zoneAnswers(zoneTemplateId))
                .andExpect(status().isCreated());
        postJson("/api/zones/" + zoneId + "/inspections", adminToken, zoneAnswers(zoneTemplateId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_INSPECTION"));
    }

    @Test
    @DisplayName("협력사는 구역 점검을 할 수 없다 (403)")
    void contractorCannotInspectZone() throws Exception {
        postJson("/api/zones/" + zoneId + "/inspections", partnerToken, zoneAnswers(zoneTemplateId))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("장비 점검표로 구역을 점검하면 400")
    void rejectsEquipmentTemplate() throws Exception {
        postJson("/api/zones/" + zoneId + "/inspections", inspectorToken,
                "{\"templateId\":" + equipmentTemplateId + ",\"answers\":[{\"seq\":1,\"ok\":true}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TEMPLATE_MISMATCH"));
    }

    @Test
    @DisplayName("같은 주기에 사용 중인 구역 점검표를 하나 더 만들면 409")
    void rejectsSecondActiveZoneTemplate() throws Exception {
        postJson("/api/checklist-templates", adminToken, "{\"name\":\"구역 일일 2\",\"target\":\"ZONE\","
                + "\"cycle\":\"DAILY\",\"items\":[\"조명\"]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ACTIVE_ZONE_TEMPLATE"));
        // 주기가 다르면 만들 수 있음
        postJson("/api/checklist-templates", adminToken, "{\"name\":\"구역 주간\",\"target\":\"ZONE\","
                + "\"cycle\":\"WEEKLY\",\"items\":[\"조명\"]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.equipmentTypeId").value(nullValue()));
    }

    @Test
    @DisplayName("구역 불량은 미할당 조치가 되고, 원청이 협력사에 할당하면 그 회사가 처리할 수 있다")
    void zoneFailureBecomesAction() throws Exception {
        postJson("/api/zones/" + zoneId + "/inspections", inspectorToken, zoneAnswers(zoneTemplateId))
                .andExpect(status().isCreated());
        // 불량 1건 → 미할당 조치 1건 (대상은 구역, 할당 기본 회사 없음)
        String list = mockMvc.perform(get("/api/actions?status=UNASSIGNED").header("Authorization", "Bearer " + inspectorToken))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].zoneName").value("자재 창고"))
                .andExpect(jsonPath("$[0].equipmentId").doesNotExist())
                .andExpect(jsonPath("$[0].ownerCompanyId").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String actionId = list.replaceAll("(?s).*?\"id\":(\\d+).*", "$1");
        postJson("/api/actions/" + actionId + "/assign", inspectorToken,
                "{\"companyId\":" + partnerId + ",\"dueDate\":\"" + java.time.LocalDate.now().plusDays(2)
                        + "\",\"instruction\":\"통로 자재 치우기\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED"));
        // 협력사가 착수·조치완료, 원청 확인 (구역 조치는 장비 상태와 상관없이 끝남)
        postJson("/api/actions/" + actionId + "/start", partnerToken, "{}").andExpect(status().isOk());
        postJson("/api/actions/" + actionId + "/complete", partnerToken, "{\"note\":\"자재 옮김\"}")
                .andExpect(status().isOk());
        postJson("/api/actions/" + actionId + "/verify", inspectorToken, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"));
    }
}
