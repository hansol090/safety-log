package com.safetylog.controller;

import com.jayway.jsonpath.JsonPath;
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
import java.util.List;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 조치 API 테스트: 불량 → 조치 자동 생성, 순서대로 처리, 반려, 권한, 장비 복구
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ActionApiTest {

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
    private JwtService jwtService;
    @Autowired
    private Clock clock;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;

    // 역할별 토큰
    private String inspectorToken;
    private String partnerToken;
    private String otherPartnerToken;

    // 협력사가 반입한 지게차
    private Long equipmentId;
    // 불량 2건에서 나온 조치 ID
    private Long firstActionId;
    private Long secondActionId;

    @BeforeEach
    void setUp() throws Exception {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // 원청 1곳, 협력사 2곳과 사용자
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company otherPartner = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        inspectorToken = jwtService.generateToken(
                userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime)));
        partnerToken = jwtService.generateToken(
                userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner)));
        otherPartnerToken = jwtService.generateToken(
                userRepository.save(new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, otherPartner)));

        // 사업장·장비·반입 점검표 (항목 2개)
        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        equipmentId = equipmentRepository.save(new Equipment(site, forklift, "FL-001", null, partner, null)).getId();
        Long entryTemplateId = templateRepository.save(ChecklistTemplate.create("지게차 반입",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.ENTRY, List.of("헤드가드", "후방 경보음"))).getId();

        // 반입 점검에서 두 항목 모두 불량 → 미할당 조치 2건, 장비는 사용 중지
        mockMvc.perform(post("/api/equipment/" + equipmentId + "/inspections")
                        .header("Authorization", "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":" + entryTemplateId + ",\"answers\":["
                                + "{\"seq\":1,\"ok\":false,\"note\":\"헤드가드 균열\"},"
                                + "{\"seq\":2,\"ok\":false,\"note\":\"경보음 안 남\"}]}"))
                .andExpect(status().isCreated());
        String list = getWith("/api/actions?equipmentId=" + equipmentId, inspectorToken)
                .andReturn().getResponse().getContentAsString();
        firstActionId = ((Number) JsonPath.read(list, "$[0].id")).longValue();
        secondActionId = ((Number) JsonPath.read(list, "$[1].id")).longValue();
        partnerCompanyId = partner.getId();
        otherPartnerCompanyId = otherPartner.getId();
        // 점검자가 두 조치를 반입 회사(협력사)에 3일 기한으로 할당
        assign(firstActionId, partnerCompanyId, LocalDate.now(clock).plusDays(3)).andExpect(status().isOk());
        assign(secondActionId, partnerCompanyId, LocalDate.now(clock).plusDays(3)).andExpect(status().isOk());
    }

    // 회사 ID
    private Long partnerCompanyId;
    private Long otherPartnerCompanyId;

    // 점검자가 조치를 할당
    private ResultActions assign(Long actionId, Long companyId, LocalDate dueDate) throws Exception {
        return postWith("/api/actions/" + actionId + "/assign", inspectorToken,
                "{\"companyId\":" + companyId + ",\"dueDate\":\"" + dueDate + "\",\"instruction\":\"부품 교체 후 사진\"}");
    }

    // 토큰을 붙여 GET
    private ResultActions getWith(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    // 토큰을 붙여 JSON POST (본문이 null이면 본문 없이)
    private ResultActions postWith(String url, String token, String json) throws Exception {
        var request = post(url).header("Authorization", "Bearer " + token);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request);
    }

    // 착수 → 조치완료 → 확인완료까지 한 번에
    private void finish(Long actionId) throws Exception {
        postWith("/api/actions/" + actionId + "/start", partnerToken, null).andExpect(status().isOk());
        postWith("/api/actions/" + actionId + "/complete", partnerToken, "{\"note\":\"부품 교체\"}")
                .andExpect(status().isOk());
        postWith("/api/actions/" + actionId + "/verify", inspectorToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"));
    }

    // 장비 상태 확인
    private void expectEquipmentStatus(String status) throws Exception {
        getWith("/api/equipment/" + equipmentId, inspectorToken).andExpect(jsonPath("$.status").value(status));
    }

    @Test
    @DisplayName("할당하면 요청 상태가 되고 담당 회사·기한·지시사항이 저장되며, 이력은 등록·할당 2줄")
    void actionsCreatedFromFailures() throws Exception {
        getWith("/api/actions/" + firstActionId, partnerToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.assigneeCompanyName").value("가상 장비임대"))
                .andExpect(jsonPath("$.itemContent").value("헤드가드"))
                .andExpect(jsonPath("$.failNote").value("헤드가드 균열"))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now(clock).plusDays(3).toString()))
                .andExpect(jsonPath("$.overdue").value(false))
                .andExpect(jsonPath("$.instruction").value("부품 교체 후 사진"))
                .andExpect(jsonPath("$.assignedByName").value("점검자"))
                .andExpect(jsonPath("$.histories.length()").value(2))
                .andExpect(jsonPath("$.histories[0].toStatus").value("UNASSIGNED"))
                .andExpect(jsonPath("$.histories[1].toStatus").value("REQUESTED"))
                .andExpect(jsonPath("$.histories[1].changedByName").value("점검자"));
        expectEquipmentStatus("SUSPENDED");
    }

    @Test
    @DisplayName("조치가 모두 확인완료되어야 장비가 다시 사용 가능해진다")
    void equipmentRestoredAfterAllVerified() throws Exception {
        finish(firstActionId);
        // 하나 남아 있으면 그대로 사용 중지
        expectEquipmentStatus("SUSPENDED");
        finish(secondActionId);
        expectEquipmentStatus("AVAILABLE");
        // 이력: 등록·할당·착수·조치완료·확인완료 5줄, 오래된 순
        getWith("/api/actions/" + firstActionId, inspectorToken)
                .andExpect(jsonPath("$.histories.length()").value(5))
                .andExpect(jsonPath("$.histories[4].toStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.actionNote").value("부품 교체"));
    }

    @Test
    @DisplayName("순서를 건너뛰면 409")
    void cannotSkipSteps() throws Exception {
        postWith("/api/actions/" + firstActionId + "/complete", partnerToken, "{\"note\":\"조치\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
        postWith("/api/actions/" + firstActionId + "/verify", inspectorToken, null)
                .andExpect(status().isConflict());
        postWith("/api/actions/" + firstActionId + "/start", partnerToken, null).andExpect(status().isOk());
        postWith("/api/actions/" + firstActionId + "/start", partnerToken, null).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("반려는 사유가 있어야 하고, 조치중으로 돌아가 다시 조치완료할 수 있다")
    void rejectAndRedo() throws Exception {
        postWith("/api/actions/" + firstActionId + "/start", partnerToken, null);
        postWith("/api/actions/" + firstActionId + "/complete", partnerToken, "{\"note\":\"조치\"}");
        postWith("/api/actions/" + firstActionId + "/reject", inspectorToken, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REJECT_REASON_REQUIRED"));
        postWith("/api/actions/" + firstActionId + "/reject", inspectorToken, "{\"comment\":\"교체 사진을 올려 주세요\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.histories[4].comment").value("교체 사진을 올려 주세요"));
        postWith("/api/actions/" + firstActionId + "/complete", partnerToken, "{\"note\":\"교체 완료, 사진 첨부\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    @DisplayName("조치 내용 없이 조치완료하면 400")
    void completeNeedsNote() throws Exception {
        postWith("/api/actions/" + firstActionId + "/start", partnerToken, null);
        postWith("/api/actions/" + firstActionId + "/complete", partnerToken, "{\"note\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.note").exists());
    }

    @Test
    @DisplayName("협력사는 확인할 수 없고, 원청 점검자는 협력사 조치를 대신 처리할 수 없다 (403)")
    void roleChecks() throws Exception {
        postWith("/api/actions/" + firstActionId + "/start", inspectorToken, null)
                .andExpect(status().isForbidden());
        postWith("/api/actions/" + firstActionId + "/start", partnerToken, null);
        postWith("/api/actions/" + firstActionId + "/complete", partnerToken, "{\"note\":\"조치\"}");
        postWith("/api/actions/" + firstActionId + "/verify", partnerToken, null)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("다른 협력사는 조치를 보거나 처리할 수 없다 (목록에서 빠지고 상세·처리는 404)")
    void otherPartnerSeesNothing() throws Exception {
        getWith("/api/actions", otherPartnerToken).andExpect(jsonPath("$.length()").value(0));
        getWith("/api/actions", partnerToken).andExpect(jsonPath("$.length()").value(2));
        getWith("/api/actions/" + firstActionId, otherPartnerToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACTION_NOT_FOUND"));
        postWith("/api/actions/" + firstActionId + "/start", otherPartnerToken, null)
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("미할당 조치는 원청만 보고, 할당 규칙(기한·역할·두 번 할당)을 지킨다")
    void assignRules() throws Exception {
        // 새 장비 점검 불량으로 미할당 조치 하나 더 만들기 (setUp의 장비는 사용 중지라 같은 장비로는 점검 불가)
        Long actionId = newUnassignedAction();
        getWith("/api/actions?status=UNASSIGNED", inspectorToken)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ownerCompanyId").value(partnerCompanyId));
        // 협력사에게는 미할당 조치가 안 보임 (목록에 없고 상세는 404)
        getWith("/api/actions", partnerToken).andExpect(jsonPath("$.length()").value(2));
        getWith("/api/actions/" + actionId, partnerToken).andExpect(status().isNotFound());
        // 원청 점검자는 조치를 대신 착수할 수 없음 (403)
        postWith("/api/actions/" + actionId + "/start", inspectorToken, null).andExpect(status().isForbidden());
        // 지난 날짜로 할당하면 400, 협력사가 할당하면 403
        assign(actionId, otherPartnerCompanyId, LocalDate.now(clock).minusDays(1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DUE_DATE"));
        postWith("/api/actions/" + actionId + "/assign", partnerToken,
                "{\"companyId\":" + partnerCompanyId + ",\"dueDate\":\"" + LocalDate.now(clock) + "\"}")
                .andExpect(status().isForbidden());
        // 반입 회사가 아닌 다른 협력사에 할당할 수도 있음 → 그 회사에 보임
        assign(actionId, otherPartnerCompanyId, LocalDate.now(clock)).andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeCompanyName").value("다른 협력사"));
        getWith("/api/actions/" + actionId, otherPartnerToken).andExpect(status().isOk());
        // 이미 할당된 조치를 다시 할당하면 409
        assign(actionId, partnerCompanyId, LocalDate.now(clock).plusDays(1)).andExpect(status().isConflict());
    }

    // 협력사 장비 한 대를 더 등록하고 반입 점검 불량으로 미할당 조치 1건을 만든 뒤 ID를 돌려줌
    private Long newUnassignedAction() throws Exception {
        Equipment fl2 = equipmentRepository.save(new Equipment(siteRepository.findAll().get(0),
                typeRepository.findAll().get(0), "FL-002", null, companyRepository.findById(partnerCompanyId).orElseThrow(), null));
        Long templateId = templateRepository.findAll().get(0).getId();
        mockMvc.perform(post("/api/equipment/" + fl2.getId() + "/inspections")
                        .header("Authorization", "Bearer " + inspectorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":" + templateId + ",\"answers\":["
                                + "{\"seq\":1,\"ok\":false,\"note\":\"헤드가드 균열\"},"
                                + "{\"seq\":2,\"ok\":true}]}"))
                .andExpect(status().isCreated());
        String list = getWith("/api/actions?status=UNASSIGNED", inspectorToken)
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(list, "$[0].id")).longValue();
    }
}
