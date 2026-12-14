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
import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 장비 점검 API 테스트: 반입 점검과 상태 변경, 기간 중복, 권한, 점검표·사진 검사
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InspectionApiTest {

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
    private StoredFileRepository fileRepository;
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

    // 협력사 담당자 (사진 소유자 테스트용)
    private User partnerUser;
    private User inspectorUser;

    // 협력사가 반입한 지게차 (반입 대기)
    private Long equipmentId;
    // 지게차 반입 점검표 (항목 2개), 일일 점검표 (항목 2개)
    private Long entryTemplateId;
    private Long dailyTemplateId;
    // 다른 장비 종류(크레인)의 일일 점검표
    private Long craneTemplateId;

    @BeforeEach
    void setUp() {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // 원청 1곳, 협력사 2곳과 사용자
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company otherPartner = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        inspectorUser = userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime));
        partnerUser = userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner));
        User otherUser = userRepository.save(new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, otherPartner));
        inspectorToken = jwtService.generateToken(inspectorUser);
        partnerToken = jwtService.generateToken(partnerUser);
        otherPartnerToken = jwtService.generateToken(otherUser);

        // 사업장, 장비 종류, 장비
        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        EquipmentType crane = typeRepository.save(new EquipmentType("크레인"));
        equipmentId = equipmentRepository.save(new Equipment(site, forklift, "FL-001", null, partner, null)).getId();

        // 점검표
        entryTemplateId = templateRepository.save(ChecklistTemplate.create("지게차 반입", InspectionTarget.EQUIPMENT,
                forklift, InspectionCycle.ENTRY, List.of("안전검사 합격증", "헤드가드"))).getId();
        dailyTemplateId = templateRepository.save(ChecklistTemplate.create("지게차 일일", InspectionTarget.EQUIPMENT,
                forklift, InspectionCycle.DAILY, List.of("브레이크", "경음기"))).getId();
        craneTemplateId = templateRepository.save(ChecklistTemplate.create("크레인 일일", InspectionTarget.EQUIPMENT,
                crane, InspectionCycle.DAILY, List.of("훅 해지장치", "와이어로프"))).getId();
    }

    // 점검 저장 요청 본문 만들기 (항목 1·2의 양호 여부와 1번 불량 사유)
    private String body(Long templateId, boolean ok1, String note1, boolean ok2) {
        return "{\"templateId\":" + templateId + ",\"answers\":["
                + "{\"seq\":1,\"ok\":" + ok1 + (note1 == null ? "" : ",\"note\":\"" + note1 + "\"") + "},"
                + "{\"seq\":2,\"ok\":" + ok2 + "}]}";
    }

    // 점검 저장 요청
    private ResultActions inspect(String token, String json) throws Exception {
        return mockMvc.perform(post("/api/equipment/" + equipmentId + "/inspections")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 토큰을 붙여 GET
    private ResultActions getWith(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    // 현재 장비 상태 확인
    private void expectEquipmentStatus(String status) throws Exception {
        getWith("/api/equipment/" + equipmentId, inspectorToken).andExpect(jsonPath("$.status").value(status));
    }

    // 반입 점검 합격시켜 사용 가능 상태로 만들기
    private void passEntry() throws Exception {
        inspect(inspectorToken, body(entryTemplateId, true, null, true)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("반입 점검 합격이면 사용 가능, 기간 키는 오늘 날짜, 항목 내용이 기록된다")
    void entryPass() throws Exception {
        inspect(inspectorToken, body(entryTemplateId, true, null, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("PASS"))
                .andExpect(jsonPath("$.periodKey").value(LocalDate.now(clock).toString()))
                .andExpect(jsonPath("$.inspectorName").value("점검자"))
                .andExpect(jsonPath("$.answers[0].content").value("안전검사 합격증"));
        expectEquipmentStatus("AVAILABLE");
    }

    @Test
    @DisplayName("반입 점검에 불량이 있으면 사용 중지")
    void entryFail() throws Exception {
        inspect(inspectorToken, body(entryTemplateId, false, "합격증 기간 만료", true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.result").value("FAIL"))
                .andExpect(jsonPath("$.answers[0].note").value("합격증 기간 만료"));
        expectEquipmentStatus("SUSPENDED");
    }

    @Test
    @DisplayName("불량 사유가 없거나 항목이 빠지면 400이고 장비 상태는 그대로")
    void invalidAnswers() throws Exception {
        inspect(inspectorToken, body(entryTemplateId, false, null, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FAIL_NOTE_REQUIRED"));
        inspect(inspectorToken, "{\"templateId\":" + entryTemplateId + ",\"answers\":[{\"seq\":1,\"ok\":true}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ANSWERS"));
        expectEquipmentStatus("PENDING_ENTRY");
    }

    @Test
    @DisplayName("반입 점검은 협력사가 할 수 없다 (403)")
    void partnerCannotDoEntry() throws Exception {
        inspect(partnerToken, body(entryTemplateId, true, null, true)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("반입 점검 전에는 일일 점검을 할 수 없다 (409)")
    void dailyBeforeEntry() throws Exception {
        inspect(inspectorToken, body(dailyTemplateId, true, null, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EQUIPMENT_NOT_INSPECTABLE"));
    }

    @Test
    @DisplayName("협력사는 자기 장비를 일일 점검할 수 있고, 같은 날 두 번째 점검은 409")
    void dailyOncePerDay() throws Exception {
        passEntry();
        inspect(partnerToken, body(dailyTemplateId, true, null, true)).andExpect(status().isCreated());
        // 점검 화면에서도 이미 점검했다고 알려 줌
        getWith("/api/equipment/" + equipmentId + "/inspection-form?cycle=DAILY", partnerToken)
                .andExpect(jsonPath("$.alreadyInspected").value(true))
                .andExpect(jsonPath("$.template.items.length()").value(2));
        inspect(inspectorToken, body(dailyTemplateId, true, null, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_INSPECTION"));
        // 이력은 반입 1건 + 일일 1건, 최신순
        getWith("/api/equipment/" + equipmentId + "/inspections", partnerToken)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].cycle").value("DAILY"));
    }

    @Test
    @DisplayName("일일 점검에서 불량이 나오면 사용 중지되고, 이후 정기 점검은 409")
    void dailyFailSuspends() throws Exception {
        passEntry();
        inspect(partnerToken, body(dailyTemplateId, false, "브레이크 밀림", true))
                .andExpect(jsonPath("$.result").value("FAIL"));
        expectEquipmentStatus("SUSPENDED");
        getWith("/api/equipment/" + equipmentId + "/inspection-form?cycle=DAILY", partnerToken)
                .andExpect(jsonPath("$.inspectable").value(false));
    }

    @Test
    @DisplayName("다른 협력사는 이 장비를 점검하거나 기록을 볼 수 없다 (404)")
    void otherPartnerSeesNothing() throws Exception {
        String json = inspect(inspectorToken, body(entryTemplateId, true, null, true))
                .andReturn().getResponse().getContentAsString();
        Number inspectionId = JsonPath.read(json, "$.id");
        inspect(otherPartnerToken, body(dailyTemplateId, true, null, true)).andExpect(status().isNotFound());
        getWith("/api/equipment/" + equipmentId + "/inspections", otherPartnerToken).andExpect(status().isNotFound());
        getWith("/api/inspections/" + inspectionId, otherPartnerToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INSPECTION_NOT_FOUND"));
        // 장비 주인 협력사는 볼 수 있음
        getWith("/api/inspections/" + inspectionId, partnerToken).andExpect(status().isOk());
    }

    @Test
    @DisplayName("사용 중지된 점검표는 409, 다른 장비 종류의 점검표는 400")
    void templateChecks() throws Exception {
        passEntry();
        inspect(inspectorToken, body(craneTemplateId, true, null, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TEMPLATE_MISMATCH"));
        templateRepository.findById(dailyTemplateId).orElseThrow().deactivate();
        inspect(inspectorToken, body(dailyTemplateId, true, null, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEMPLATE_INACTIVE"));
    }

    @Test
    @DisplayName("본인이 올린 사진만 붙일 수 있고, 붙인 사진은 이미지 주소로 내려준다")
    void photoMustBeOwn() throws Exception {
        StoredFile partnerPhoto = fileRepository.save(new StoredFile("partner-photo.png", partnerUser,
                "a.png", "image/png", 10, LocalDateTime.now(clock)));
        StoredFile myPhoto = fileRepository.save(new StoredFile("inspector-photo.png", inspectorUser,
                "b.png", "image/png", 10, LocalDateTime.now(clock)));
        String withPhoto = "{\"templateId\":" + entryTemplateId + ",\"answers\":["
                + "{\"seq\":1,\"ok\":true,\"photoFileId\":%d},{\"seq\":2,\"ok\":true}]}";
        // 남이 올린 사진 → 400
        inspect(inspectorToken, withPhoto.formatted(partnerPhoto.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PHOTO"));
        // 본인 사진 → 저장되고 주소로 응답
        inspect(inspectorToken, withPhoto.formatted(myPhoto.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.answers[0].photoUrl").value("/api/files/inspector-photo.png"));
    }
}
