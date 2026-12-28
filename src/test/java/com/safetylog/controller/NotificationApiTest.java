package com.safetylog.controller;

import com.safetylog.entity.*;
import com.safetylog.repository.*;
import com.safetylog.service.JwtService;
import com.safetylog.service.MissedInspectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 미점검 알림 테스트: 받는 사람과 내용, 다시 돌려도 중복 없음, 내 알림만 읽기, 수동 실행 권한
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationApiTest {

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
    private EquipmentRepository equipmentRepository;
    @Autowired
    private ChecklistTemplateRepository templateRepository;
    @Autowired
    private InspectionRepository inspectionRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private MissedInspectionService missedInspectionService;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private Clock clock;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;
    // 사용자
    private User admin;
    private User partner;
    // 토큰
    private String adminToken;
    private String inspectorToken;
    private String partnerToken;
    private String otherPartnerToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partnerCompany = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company otherCompany = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        admin = userRepository.save(new User("관리자", "admin@test.com", "x", Role.ADMIN, prime));
        User inspector = userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime));
        partner = userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partnerCompany));
        User other = userRepository.save(new User("다른 협력사", "other@test.com", "x", Role.CONTRACTOR, otherCompany));
        adminToken = jwtService.generateToken(admin);
        inspectorToken = jwtService.generateToken(inspector);
        partnerToken = jwtService.generateToken(partner);
        otherPartnerToken = jwtService.generateToken(other);

        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        ChecklistTemplate daily = templateRepository.save(ChecklistTemplate.create("지게차 일일",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.DAILY, List.of("브레이크")));
        ChecklistTemplate zoneDaily = templateRepository.save(ChecklistTemplate.create("구역 일일",
                InspectionTarget.ZONE, null, InspectionCycle.DAILY, List.of("통로 확보")));

        // FL-001(협력사): 오늘 미점검 / FL-002(다른 협력사): 오늘 점검 완료 / FL-003(협력사): 반입 대기라 대상 아님
        Equipment fl1 = new Equipment(site, forklift, "FL-001", null, partnerCompany, null);
        fl1.changeStatus(EquipmentStatus.AVAILABLE);
        equipmentRepository.save(fl1);
        Equipment fl2 = new Equipment(site, forklift, "FL-002", null, otherCompany, null);
        fl2.changeStatus(EquipmentStatus.AVAILABLE);
        equipmentRepository.save(fl2);
        equipmentRepository.save(new Equipment(site, forklift, "FL-003", null, partnerCompany, null));

        // 구역 2곳 중 출하장만 오늘 점검 완료
        zoneRepository.save(new Zone(site, "자재 창고"));
        Zone shipping = zoneRepository.save(new Zone(site, "출하장"));

        LocalDateTime now = LocalDateTime.now(clock);
        List<Inspection.AnswerInput> ok = List.of(new Inspection.AnswerInput(1, true, null, null));
        inspectionRepository.save(Inspection.ofEquipment(fl2, daily, inspector, now, ok, null));
        inspectionRepository.save(Inspection.ofZone(shipping, zoneDaily, inspector, now, ok, null));
    }

    // 사용자의 첫 알림 ID
    private Long firstNotificationId(User user) {
        return notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId(), PageRequest.of(0, 1))
                .get(0).getId();
    }

    @Test
    @DisplayName("원청은 사업장 전체 미점검 장비·구역을, 협력사는 자기 회사 장비만 알림 받고, 다시 돌려도 중복이 없다")
    void createsNotificationsOncePerUser() throws Exception {
        // 관리자·점검자·협력사 3명 (다른 협력사는 장비를 다 점검해서 없음)
        assertThat(missedInspectionService.notifyDailyMissed()).isEqualTo(3);
        // 같은 날 다시 돌려도 새로 만들지 않음
        assertThat(missedInspectionService.notifyDailyMissed()).isZero();

        mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1))
                .andExpect(jsonPath("$.items[0].title").value("[인천 1공장] 오늘 일일 점검 미실시: 장비 1대, 구역 1곳"))
                .andExpect(jsonPath("$.items[0].message").value("장비: FL-001(가상 장비임대)\n구역: 자재 창고"));
        mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + partnerToken))
                .andExpect(jsonPath("$.items[0].title").value(containsString("우리 회사 장비 1대")))
                .andExpect(jsonPath("$.items[0].message").value("장비: FL-001"));
        mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + otherPartnerToken))
                .andExpect(jsonPath("$.unreadCount").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    @DisplayName("내 알림만 읽음 처리할 수 있다 (다른 사람 알림은 404)")
    void readsOnlyOwnNotification() throws Exception {
        missedInspectionService.notifyDailyMissed();
        Long adminNotificationId = firstNotificationId(admin);
        Long partnerNotificationId = firstNotificationId(partner);

        // 협력사가 관리자 알림을 읽으려 하면 404
        mockMvc.perform(patch("/api/notifications/" + adminNotificationId + "/read")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
        // 내 알림은 읽음 처리되고 안 읽은 수가 0이 됨
        mockMvc.perform(patch("/api/notifications/" + partnerNotificationId + "/read")
                        .header("Authorization", "Bearer " + partnerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(get("/api/notifications").header("Authorization", "Bearer " + partnerToken))
                .andExpect(jsonPath("$.unreadCount").value(0));
        // 모두 읽음 (관리자는 1건)
        mockMvc.perform(patch("/api/notifications/read-all").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(1));
    }

    @Test
    @DisplayName("미점검 알림 바로 만들기는 관리자만 (점검자 403)")
    void onlyAdminRunsNow() throws Exception {
        mockMvc.perform(post("/api/notifications/missed-inspections/run")
                        .header("Authorization", "Bearer " + inspectorToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/notifications/missed-inspections/run")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(3));
    }
}
