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

// 장비 등록 승인 API 테스트: 협력사 신청 → 원청 승인·반려 → 재신청
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EquipmentApprovalApiTest {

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
    private String inspectorToken;
    private String partnerToken;
    private String otherPartnerToken;

    // 협력사 회사 ID
    private Long partnerId;
    // 신청에 쓸 사업장·장비 종류 ID
    private Long siteId;
    private Long typeId;

    @BeforeEach
    void setUp() throws Exception {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // 원청 1곳, 협력사 2곳
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company other = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        partnerId = partner.getId();
        // 로그인 API를 거치지 않고 토큰을 바로 발급
        adminToken = jwtService.generateToken(userRepository.save(
                new User("관리자", "admin@test.com", "x", Role.ADMIN, prime)));
        inspectorToken = jwtService.generateToken(userRepository.save(
                new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime)));
        partnerToken = jwtService.generateToken(userRepository.save(
                new User("박임대", "partner@test.com", "x", Role.CONTRACTOR, partner)));
        otherPartnerToken = jwtService.generateToken(userRepository.save(
                new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, other)));
        // 사업장·장비 종류는 관리자가 미리 만들어 둠
        siteId = idOf(postJson("/api/sites", adminToken, "{\"name\":\"인천 1공장\"}"));
        typeId = idOf(postJson("/api/equipment-types", adminToken, "{\"name\":\"지게차\"}"));
    }

    // 토큰을 붙여 JSON POST
    private ResultActions postJson(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 토큰을 붙여 JSON PUT
    private ResultActions putJson(String url, String token, String json) throws Exception {
        return mockMvc.perform(put(url).header("Authorization", "Bearer " + token)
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

    // 신청 본문 (관리번호만 바꿔 가며 사용)
    private String applyBody(String manageNo) {
        return "{\"siteId\":" + siteId + ",\"typeId\":" + typeId + ",\"manageNo\":\"" + manageNo + "\"}";
    }

    // 협력사가 장비 한 대를 신청하고 ID를 돌려줌
    private Long apply(String manageNo) throws Exception {
        return idOf(postJson("/api/equipment/requests", partnerToken, applyBody(manageNo))
                .andExpect(status().isCreated()));
    }

    @Test
    @DisplayName("협력사가 신청하면 자기 회사 장비로 승인 대기가 되고, QR은 아직 만들 수 없다")
    void applyStartsPending() throws Exception {
        // 반입 회사를 다른 회사로 보내도 무시되고 토큰의 회사로 들어감
        Long id = idOf(postJson("/api/equipment/requests", partnerToken,
                "{\"siteId\":" + siteId + ",\"typeId\":" + typeId + ",\"manageNo\":\"fl-101\",\"ownerCompanyId\":999}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPROVAL_PENDING"))
                .andExpect(jsonPath("$.manageNo").value("FL-101"))
                .andExpect(jsonPath("$.ownerCompanyId").value(partnerId)));
        // 승인 전에는 QR 이미지 요청이 409
        getWith("/api/equipment/" + id + "/qr", adminToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EQUIPMENT_NOT_APPROVED"));
        // 승인 대기 목록에 보임
        getWith("/api/equipment?status=APPROVAL_PENDING", inspectorToken)
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("원청만 신청할 수 없고, 협력사는 직접 등록·승인을 할 수 없다 (403)")
    void rolesAreSeparated() throws Exception {
        postJson("/api/equipment/requests", adminToken, applyBody("FL-102")).andExpect(status().isForbidden());
        Long id = apply("FL-103");
        postJson("/api/equipment/" + id + "/approve", partnerToken, "{}").andExpect(status().isForbidden());
        postJson("/api/equipment/" + id + "/reject", partnerToken, "{\"reason\":\"x\"}").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("점검자가 승인하면 반입 대기로 바뀌고 QR이 발급되며, 두 번 승인하면 409")
    void approve() throws Exception {
        Long id = apply("FL-104");
        postJson("/api/equipment/" + id + "/approve", inspectorToken, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_ENTRY"));
        // 이제 QR 이미지를 만들 수 있음
        getWith("/api/equipment/" + id + "/qr", adminToken).andExpect(status().isOk());
        // 이미 승인된 장비를 다시 승인하면 409
        postJson("/api/equipment/" + id + "/approve", adminToken, "{}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
    }

    @Test
    @DisplayName("반려는 사유가 필수이고, 협력사가 고쳐서 재신청하면 다시 승인 대기가 된다")
    void rejectAndResubmit() throws Exception {
        Long id = apply("FL-105");
        // 사유 없이 반려하면 400
        postJson("/api/equipment/" + id + "/reject", adminToken, "{\"reason\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REJECT_REASON_REQUIRED"));
        postJson("/api/equipment/" + id + "/reject", adminToken, "{\"reason\":\"안전검사 증빙 누락\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        // 다른 협력사는 남의 장비를 재신청할 수 없음 (존재도 숨김 404)
        putJson("/api/equipment/" + id + "/request", otherPartnerToken, applyBody("FL-105"))
                .andExpect(status().isNotFound());
        // 관리번호를 고쳐서 재신청
        putJson("/api/equipment/" + id + "/request", partnerToken, applyBody("FL-105A"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVAL_PENDING"))
                .andExpect(jsonPath("$.manageNo").value("FL-105A"));
        // 승인 대기 상태에서 또 재신청하면 409
        putJson("/api/equipment/" + id + "/request", partnerToken, applyBody("FL-105A"))
                .andExpect(status().isConflict());
        // 이력: 신청 → 반려(사유) → 재신청
        getWith("/api/equipment/" + id + "/approvals", partnerToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].action").value("REQUESTED"))
                .andExpect(jsonPath("$[1].action").value("REJECTED"))
                .andExpect(jsonPath("$[1].comment").value("안전검사 증빙 누락"))
                .andExpect(jsonPath("$[1].actedByName").value("관리자"))
                .andExpect(jsonPath("$[2].action").value("RESUBMITTED"));
    }

    @Test
    @DisplayName("관리번호가 이미 있으면 신청도 재신청도 409")
    void duplicateManageNo() throws Exception {
        apply("FL-106");
        postJson("/api/equipment/requests", partnerToken, applyBody("fl-106"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_MANAGE_NO"));
        Long id = apply("FL-107");
        postJson("/api/equipment/" + id + "/reject", adminToken, "{\"reason\":\"모델명 확인 필요\"}");
        putJson("/api/equipment/" + id + "/request", partnerToken, applyBody("FL-106"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("관리자가 직접 등록하면 바로 반입 대기이고 '직접 등록' 이력이 남는다")
    void adminRegisterIsApproved() throws Exception {
        Long id = idOf(postJson("/api/equipment", adminToken,
                "{\"siteId\":" + siteId + ",\"typeId\":" + typeId + ",\"manageNo\":\"FL-108\",\"ownerCompanyId\":"
                        + partnerId + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_ENTRY")));
        getWith("/api/equipment/" + id + "/approvals", adminToken)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].action").value("REGISTERED"));
    }
}
