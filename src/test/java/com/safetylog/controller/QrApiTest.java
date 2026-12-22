package com.safetylog.controller;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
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

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// QR API 테스트: QR 이미지 내용, QR 찍기(주기별 상태·역할), 재발급, 회사별 범위
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class QrApiTest {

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
    private String adminToken;
    private String partnerToken;
    private String otherPartnerToken;
    // 협력사의 사용 가능 지게차 (정기검사 20일 뒤 만료)
    private Equipment forklift;
    // 지게차 일일 점검표 ID
    private Long dailyTemplateId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company other = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        adminToken = jwtService.generateToken(
                userRepository.save(new User("관리자", "admin@test.com", "x", Role.ADMIN, prime)));
        partnerToken = jwtService.generateToken(
                userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner)));
        otherPartnerToken = jwtService.generateToken(
                userRepository.save(new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, other)));

        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        EquipmentType type = typeRepository.save(new EquipmentType("지게차"));
        // 지게차 점검표: 반입·일일·주간 (월간 없음)
        templateRepository.save(ChecklistTemplate.create("지게차 반입", InspectionTarget.EQUIPMENT, type,
                InspectionCycle.ENTRY, List.of("안전검사 합격증")));
        dailyTemplateId = templateRepository.save(ChecklistTemplate.create("지게차 일일", InspectionTarget.EQUIPMENT,
                type, InspectionCycle.DAILY, List.of("브레이크"))).getId();
        templateRepository.save(ChecklistTemplate.create("지게차 주간", InspectionTarget.EQUIPMENT, type,
                InspectionCycle.WEEKLY, List.of("포크 균열")));

        forklift = new Equipment(site, type, "FL-001", "FD25", partner, LocalDate.now(clock).plusDays(20));
        forklift.changeStatus(EquipmentStatus.AVAILABLE);
        equipmentRepository.save(forklift);
    }

    // 토큰을 붙여 GET
    private ResultActions getWith(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    @Test
    @DisplayName("관리자는 QR PNG를 받고, QR에는 화면 주소 + /qr/토큰이 들어 있다")
    void qrImageContainsScanUrl() throws Exception {
        byte[] png = getWith("/api/equipment/" + forklift.getId() + "/qr", adminToken)
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
        // 만든 이미지를 실제로 QR 리더로 읽어 내용 확인
        var image = ImageIO.read(new ByteArrayInputStream(png));
        String text = new MultiFormatReader().decode(
                new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)))).getText();
        assertThat(text).isEqualTo("http://localhost:5173/qr/" + forklift.getQrToken());
        // 협력사는 QR 이미지를 만들 수 없음
        getWith("/api/equipment/" + forklift.getId() + "/qr", partnerToken).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("QR을 찍으면 장비 정보와 점검표가 있는 주기별 상태가 나온다")
    void scanShowsCycles() throws Exception {
        // 오늘 일일 점검을 먼저 해 둠
        mockMvc.perform(post("/api/equipment/" + forklift.getId() + "/inspections")
                        .header("Authorization", "Bearer " + partnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateId\":" + dailyTemplateId + ",\"answers\":[{\"seq\":1,\"ok\":true}]}"))
                .andExpect(status().isCreated());

        getWith("/api/qr/" + forklift.getQrToken(), partnerToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.manageNo").value("FL-001"))
                .andExpect(jsonPath("$.siteName").value("인천 1공장"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                // 정기검사 20일 뒤 만료 → 임박
                .andExpect(jsonPath("$.legalInspectionDueSoon").value(true))
                .andExpect(jsonPath("$.openActionCount").value(0))
                // 점검표가 있는 주기 3개 (월간은 없음)
                .andExpect(jsonPath("$.cycles.length()").value(3))
                // 반입: 이미 사용 가능 장비라 할 수 없음
                .andExpect(jsonPath("$.cycles[0].cycle").value("ENTRY"))
                .andExpect(jsonPath("$.cycles[0].inspectable").value(false))
                // 일일: 오늘 이미 함
                .andExpect(jsonPath("$.cycles[1].cycle").value("DAILY"))
                .andExpect(jsonPath("$.cycles[1].alreadyInspected").value(true))
                .andExpect(jsonPath("$.cycles[1].inspectable").value(false))
                // 주간: 아직 안 함, 할 수 있음
                .andExpect(jsonPath("$.cycles[2].cycle").value("WEEKLY"))
                .andExpect(jsonPath("$.cycles[2].alreadyInspected").value(false))
                .andExpect(jsonPath("$.cycles[2].inspectable").value(true));
    }

    @Test
    @DisplayName("다른 회사 장비 QR과 없는 QR은 똑같이 404")
    void otherCompanyAndUnknownAreNotFound() throws Exception {
        getWith("/api/qr/" + forklift.getQrToken(), otherPartnerToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QR_NOT_FOUND"));
        getWith("/api/qr/unknown-token-0000000", adminToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("QR_NOT_FOUND"));
    }

    @Test
    @DisplayName("재발급하면 이전 QR은 404, 새 QR은 열린다 (협력사는 재발급 불가)")
    void reissue() throws Exception {
        String oldToken = forklift.getQrToken();
        mockMvc.perform(post("/api/equipment/" + forklift.getId() + "/qr/reissue")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isForbidden());
        String json = mockMvc.perform(post("/api/equipment/" + forklift.getId() + "/qr/reissue")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String scanUrl = JsonPath.read(json, "$.scanUrl");
        String newToken = scanUrl.substring(scanUrl.lastIndexOf('/') + 1);
        assertThat(newToken).isNotEqualTo(oldToken);
        getWith("/api/qr/" + oldToken, adminToken).andExpect(status().isNotFound());
        getWith("/api/qr/" + newToken, adminToken).andExpect(status().isOk());
    }
}
