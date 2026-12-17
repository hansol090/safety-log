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

// TBM 일지 API 테스트: 오늘 날짜로 작성, 구역 검사, 참석자 중복, 회사별 조회, 당일만 수정
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TbmApiTest {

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
    private TbmLogRepository tbmRepository;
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

    // 협력사 사용자·회사 (지난 TBM 만들 때 사용)
    private User partnerUser;
    private Company partner;
    // 사업장 두 곳과 구역
    private Site site;
    private Long siteId;
    private Long zoneId;
    private Long otherSiteZoneId;

    @BeforeEach
    void setUp() {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        partner = companyRepository.save(new Company("가상 설비공사", CompanyType.CONTRACTOR));
        Company otherPartner = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        inspectorToken = jwtService.generateToken(
                userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime)));
        partnerUser = userRepository.save(new User("작업반장", "partner@test.com", "x", Role.CONTRACTOR, partner));
        partnerToken = jwtService.generateToken(partnerUser);
        otherPartnerToken = jwtService.generateToken(
                userRepository.save(new User("다른 반장", "other@test.com", "x", Role.CONTRACTOR, otherPartner)));

        site = siteRepository.save(new Site(prime, "인천 1공장", null));
        siteId = site.getId();
        zoneId = zoneRepository.save(new Zone(site, "조립 1라인")).getId();
        Site otherSite = siteRepository.save(new Site(prime, "인천 2공장", null));
        otherSiteZoneId = zoneRepository.save(new Zone(otherSite, "도장 라인")).getId();
    }

    // TBM 작성 요청 본문 (참석자 JSON 배열을 그대로 받음)
    private String body(Long zone, String attendeesJson) {
        return "{\"siteId\":" + siteId + (zone == null ? "" : ",\"zoneId\":" + zone)
                + ",\"workContent\":\"컨베이어 모터 교체\",\"hazards\":\"끼임: 전원 차단·잠금 후 작업\""
                + ",\"attendees\":" + attendeesJson + "}";
    }

    // 참석자 2명
    private static final String TWO = "[{\"name\":\"김작업\",\"companyName\":\"가상 설비공사\"},"
            + "{\"name\":\"이작업\",\"companyName\":\"가상 설비공사\"}]";

    // 토큰을 붙여 JSON POST
    private ResultActions postJson(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 토큰을 붙여 GET
    private ResultActions getWith(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", "Bearer " + token));
    }

    // 협력사 반장이 TBM을 작성하고 ID를 돌려줌
    private Long writeByPartner() throws Exception {
        String json = postJson("/api/tbm", partnerToken, body(zoneId, TWO))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    @Test
    @DisplayName("TBM은 오늘 날짜, 작성자 회사로 기록되고 참석자 명단이 저장된다")
    void write() throws Exception {
        postJson("/api/tbm", partnerToken, body(zoneId, TWO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workDate").value(LocalDate.now(clock).toString()))
                .andExpect(jsonPath("$.companyName").value("가상 설비공사"))
                .andExpect(jsonPath("$.leaderName").value("작업반장"))
                .andExpect(jsonPath("$.zoneName").value("조립 1라인"))
                .andExpect(jsonPath("$.attendeeCount").value(2))
                .andExpect(jsonPath("$.attendees[1].name").value("이작업"));
    }

    @Test
    @DisplayName("다른 사업장의 구역이면 400, 참석자가 없으면 400, 같은 참석자가 두 번이면 400")
    void invalidInput() throws Exception {
        postJson("/api/tbm", partnerToken, body(otherSiteZoneId, TWO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ZONE_NOT_IN_SITE"));
        postJson("/api/tbm", partnerToken, body(null, "[]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.attendees").exists());
        postJson("/api/tbm", partnerToken, body(null, "[{\"name\":\"김작업\",\"companyName\":\"가상 설비공사\"},"
                + "{\"name\":\" 김작업 \",\"companyName\":\"가상 설비공사\"}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DUPLICATE_ATTENDEE"));
    }

    @Test
    @DisplayName("협력사는 자기 회사 TBM만 보이고, 다른 회사 TBM 상세는 404")
    void visibility() throws Exception {
        Long id = writeByPartner();
        getWith("/api/tbm?siteId=" + siteId, partnerToken).andExpect(jsonPath("$.length()").value(1));
        getWith("/api/tbm?siteId=" + siteId, inspectorToken).andExpect(jsonPath("$.length()").value(1));
        getWith("/api/tbm?siteId=" + siteId, otherPartnerToken).andExpect(jsonPath("$.length()").value(0));
        getWith("/api/tbm/" + id, otherPartnerToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TBM_NOT_FOUND"));
    }

    @Test
    @DisplayName("늦은 참석자는 작성자만 당일에 추가할 수 있다 (다른 사람 403)")
    void addLateAttendee() throws Exception {
        Long id = writeByPartner();
        String late = "{\"attendees\":[{\"name\":\"박지각\",\"companyName\":\"가상 설비공사\"}]}";
        postJson("/api/tbm/" + id + "/attendees", inspectorToken, late).andExpect(status().isForbidden());
        postJson("/api/tbm/" + id + "/attendees", partnerToken, late)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attendeeCount").value(3));
    }

    @Test
    @DisplayName("작업일이 지난 TBM은 참석자를 추가할 수 없고(409), 기간 조회에는 나온다")
    void pastTbmIsLocked() throws Exception {
        // 어제 작성된 TBM을 직접 저장 (API는 항상 오늘 날짜로만 작성하므로)
        LocalDateTime yesterday = LocalDateTime.now(clock).minusDays(1);
        Long pastId = tbmRepository.save(TbmLog.write(site, null, partner, partnerUser, yesterday,
                "배관 보온 작업", "추락: 안전대 착용", null,
                List.of(new TbmLog.AttendeeInput("김작업", "가상 설비공사")))).getId();
        postJson("/api/tbm/" + pastId + "/attendees", partnerToken,
                "{\"attendees\":[{\"name\":\"박지각\",\"companyName\":\"가상 설비공사\"}]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TBM_LOCKED"));
        writeByPartner();
        // 기간을 안 주면 오늘 것만, 어제~오늘이면 2건
        getWith("/api/tbm", partnerToken).andExpect(jsonPath("$.length()").value(1));
        LocalDate today = LocalDate.now(clock);
        getWith("/api/tbm?from=" + today.minusDays(1) + "&to=" + today, partnerToken)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].workContent").value("배관 보온 작업"));
        // 시작일이 끝일보다 늦으면 400
        getWith("/api/tbm?from=" + today + "&to=" + today.minusDays(1), partnerToken)
                .andExpect(status().isBadRequest());
    }
}
