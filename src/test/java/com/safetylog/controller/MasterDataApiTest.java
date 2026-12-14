package com.safetylog.controller;

import com.jayway.jsonpath.JsonPath;
import com.safetylog.entity.Company;
import com.safetylog.entity.CompanyType;
import com.safetylog.entity.Role;
import com.safetylog.entity.User;
import com.safetylog.repository.CompanyRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 기준 데이터 API 테스트: 사업장·구역, 장비 대장(상태·권한), 점검표 규칙
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MasterDataApiTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;

    // 역할별 액세스 토큰
    private String adminToken;
    private String partnerToken;
    private String otherPartnerToken;

    // 회사 ID
    private Long primeId;
    private Long partnerId;
    private Long otherPartnerId;

    @BeforeEach
    void setUp() {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // 원청 1곳, 협력사 2곳
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company otherPartner = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        primeId = prime.getId();
        partnerId = partner.getId();
        otherPartnerId = otherPartner.getId();
        // 로그인 API를 거치지 않고 토큰을 바로 발급 (로그인은 AuthApiTest에서 따로 검증)
        adminToken = jwtService.generateToken(userRepository.save(
                new User("관리자", "admin@test.com", "x", Role.ADMIN, prime)));
        partnerToken = jwtService.generateToken(userRepository.save(
                new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner)));
        otherPartnerToken = jwtService.generateToken(userRepository.save(
                new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, otherPartner)));
    }

    // 토큰을 붙여 JSON POST
    private ResultActions postJson(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 토큰을 붙여 GET
    private ResultActions getWith(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    // 응답 JSON에서 id 꺼내기
    private Long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    // 사업장·장비 종류를 만들고 장비 한 대를 등록하는 도우미 (반입 회사 지정)
    private Long registerEquipment(String manageNo, Long ownerCompanyId) throws Exception {
        Long siteId = idOf(postJson("/api/sites", adminToken, "{\"name\":\"인천 1공장\"}"));
        Long typeId = idOf(postJson("/api/equipment-types", adminToken, "{\"name\":\"지게차-" + manageNo + "\"}"));
        return idOf(postJson("/api/equipment", adminToken,
                "{\"siteId\":" + siteId + ",\"typeId\":" + typeId + ",\"manageNo\":\"" + manageNo
                        + "\",\"ownerCompanyId\":" + ownerCompanyId + "}")
                .andExpect(status().isCreated()));
    }

    @Test
    @DisplayName("구역은 같은 사업장에 같은 이름이 있으면 409")
    void duplicateZone() throws Exception {
        Long siteId = idOf(postJson("/api/sites", adminToken, "{\"name\":\"인천 1공장\"}").andExpect(status().isCreated()));
        postJson("/api/sites/" + siteId + "/zones", adminToken, "{\"name\":\"조립 1라인\"}").andExpect(status().isCreated());
        postJson("/api/sites/" + siteId + "/zones", adminToken, "{\"name\":\"조립 1라인\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NAME"));
    }

    @Test
    @DisplayName("장비는 반입 대기로 등록되고, 관리번호는 대문자로 통일되어 대소문자만 다른 번호는 409")
    void registerEquipment() throws Exception {
        Long id = registerEquipment("fl-001", partnerId);
        getWith("/api/equipment/" + id, adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_ENTRY"))
                .andExpect(jsonPath("$.manageNo").value("FL-001"));
        // 같은 번호를 소문자로 다시 등록 → 409
        Long siteId = idOf(postJson("/api/sites", adminToken, "{\"name\":\"인천 2공장\"}"));
        Long typeId = idOf(postJson("/api/equipment-types", adminToken, "{\"name\":\"크레인\"}"));
        postJson("/api/equipment", adminToken, "{\"siteId\":" + siteId + ",\"typeId\":" + typeId
                + ",\"manageNo\":\"FL-001\",\"ownerCompanyId\":" + primeId + "}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_MANAGE_NO"));
    }

    @Test
    @DisplayName("관리번호에 영문·숫자·하이픈 외의 글자가 있으면 400")
    void invalidManageNo() throws Exception {
        postJson("/api/equipment", adminToken,
                "{\"siteId\":1,\"typeId\":1,\"manageNo\":\"지게차 1호\",\"ownerCompanyId\":1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.manageNo").exists());
    }

    @Test
    @DisplayName("협력사 담당자는 장비를 등록할 수 없다 (403)")
    void partnerCannotRegister() throws Exception {
        postJson("/api/equipment", partnerToken,
                "{\"siteId\":1,\"typeId\":1,\"manageNo\":\"FL-009\",\"ownerCompanyId\":1}")
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("협력사 담당자는 자기 회사 장비만 목록에 보이고, 다른 회사 장비 상세는 404")
    void partnerSeesOnlyOwnEquipment() throws Exception {
        Long mine = registerEquipment("FL-101", partnerId);
        Long others = registerEquipment("FL-201", otherPartnerId);
        // 목록: 자기 회사 장비 1대만
        getWith("/api/equipment", partnerToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mine));
        // 다른 회사 장비 상세: 있는지조차 알 수 없게 404
        getWith("/api/equipment/" + others, partnerToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EQUIPMENT_NOT_FOUND"));
        // 관리자는 둘 다 보임
        getWith("/api/equipment", adminToken).andExpect(jsonPath("$.length()").value(2));
        // 다른 협력사는 자기 장비 1대만
        getWith("/api/equipment", otherPartnerToken).andExpect(jsonPath("$[0].id").value(others));
    }

    @Test
    @DisplayName("반출된 장비를 다시 반출하면 409")
    void removeTwice() throws Exception {
        Long id = registerEquipment("FL-301", primeId);
        postJson("/api/equipment/" + id + "/remove", adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"));
        postJson("/api/equipment/" + id + "/remove", adminToken, "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
    }

    @Test
    @DisplayName("장비 점검표는 같은 종류·주기에 하나만 사용 중일 수 있고, 이전 것을 사용 중지하면 새로 만들 수 있다")
    void oneActiveTemplatePerTypeAndCycle() throws Exception {
        Long typeId = idOf(postJson("/api/equipment-types", adminToken, "{\"name\":\"고소작업대\"}"));
        String body = "{\"name\":\"고소작업대 일일\",\"target\":\"EQUIPMENT\",\"equipmentTypeId\":" + typeId
                + ",\"cycle\":\"DAILY\",\"items\":[\"과상승 방지장치\",\"아웃트리거\"]}";
        // 첫 점검표 생성 (항목 2개, 1번부터)
        Long first = idOf(postJson("/api/checklist-templates", adminToken, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].seq").value(1))
                .andExpect(jsonPath("$.itemCount").value(2)));
        // 같은 종류·주기 → 409
        postJson("/api/checklist-templates", adminToken, body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ACTIVE_TEMPLATE"));
        // 이전 것 사용 중지 후 다시 만들면 성공
        mockMvc.perform(patch("/api/checklist-templates/" + first + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        postJson("/api/checklist-templates", adminToken, body).andExpect(status().isCreated());
        // 사용 중인 점검표만 조회하면 1개
        getWith("/api/checklist-templates?active=true", adminToken)
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("장비 점검표에 장비 종류가 없으면 400(INVALID_TEMPLATE)")
    void equipmentTemplateWithoutType() throws Exception {
        postJson("/api/checklist-templates", adminToken,
                "{\"name\":\"이상한 점검표\",\"target\":\"EQUIPMENT\",\"cycle\":\"DAILY\",\"items\":[\"항목\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TEMPLATE"));
    }

    @Test
    @DisplayName("협력사 담당자도 점검표는 조회할 수 있지만 만들 수는 없다")
    void partnerCanReadTemplatesOnly() throws Exception {
        getWith("/api/checklist-templates", partnerToken).andExpect(status().isOk());
        postJson("/api/checklist-templates", partnerToken,
                "{\"name\":\"구역 일일\",\"target\":\"ZONE\",\"cycle\":\"DAILY\",\"items\":[\"통로 확보\"]}")
                .andExpect(status().isForbidden());
    }
}
