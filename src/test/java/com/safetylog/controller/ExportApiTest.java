package com.safetylog.controller;

import com.safetylog.entity.*;
import com.safetylog.repository.*;
import com.safetylog.service.JwtService;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 엑셀 API 테스트: 점검 기록·불량 항목 시트, 협력사 범위, 기간 검사, 조치 현황과 파일 이름
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExportApiTest {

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
    private InspectionRepository inspectionRepository;
    @Autowired
    private CorrectiveActionRepository actionRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private Clock clock;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;
    // 역할별 토큰
    private String inspectorToken;
    private String partnerToken;
    // 오늘 날짜 (테스트 시계 기준)
    private LocalDate today;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        today = LocalDate.now(clock);
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company partner = companyRepository.save(new Company("가상 장비임대", CompanyType.CONTRACTOR));
        Company other = companyRepository.save(new Company("다른 협력사", CompanyType.CONTRACTOR));
        User inspector = userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, prime));
        inspectorToken = jwtService.generateToken(inspector);
        partnerToken = jwtService.generateToken(
                userRepository.save(new User("협력사", "partner@test.com", "x", Role.CONTRACTOR, partner)));

        Site site = siteRepository.save(new Site(prime, "인천 1공장", null));
        EquipmentType forklift = typeRepository.save(new EquipmentType("지게차"));
        ChecklistTemplate daily = templateRepository.save(ChecklistTemplate.create("지게차 일일",
                InspectionTarget.EQUIPMENT, forklift, InspectionCycle.DAILY, List.of("브레이크", "경음기")));

        // 협력사 장비 FL-001: 오늘 불량 1건 → 기한 3일 지난 조치 / 다른 협력사 장비 FL-002: 오늘 양호
        Equipment fl1 = equipmentRepository.save(new Equipment(site, forklift, "FL-001", null, partner, null));
        Equipment fl2 = equipmentRepository.save(new Equipment(site, forklift, "FL-002", null, other, null));
        LocalDateTime now = LocalDateTime.now(clock);
        Inspection failed = inspectionRepository.save(Inspection.ofEquipment(fl1, daily, inspector, now,
                List.of(new Inspection.AnswerInput(1, false, "브레이크 밀림", null),
                        new Inspection.AnswerInput(2, true, null, null)), "오후 재점검"));
        inspectionRepository.save(Inspection.ofEquipment(fl2, daily, inspector, now,
                List.of(new Inspection.AnswerInput(1, true, null, null),
                        new Inspection.AnswerInput(2, true, null, null)), null));
        actionRepository.save(CorrectiveAction.request(failed.getAnswers().get(0), fl1, today.minusDays(3), now));
        // 기간 밖(지난달 이전) 점검은 엑셀에 안 나와야 함
        inspectionRepository.save(Inspection.ofEquipment(fl2, daily, inspector, now.minusDays(40),
                List.of(new Inspection.AnswerInput(1, true, null, null),
                        new Inspection.AnswerInput(2, true, null, null)), null));
    }

    // 엑셀을 받아 통합문서로 열기
    private Workbook download(String url, String token) throws Exception {
        MvcResult result = mockMvc.perform(get(url).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        return new XSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()));
    }

    // 오늘 하루 기간 조건
    private String todayRange() {
        return "?from=" + today + "&to=" + today;
    }

    @Test
    @DisplayName("원청은 기간 안의 모든 점검 기록과 불량 항목을 받는다")
    void primeExportsInspections() throws Exception {
        try (Workbook workbook = download("/api/exports/inspections" + todayRange(), inspectorToken)) {
            Sheet records = workbook.getSheet("점검 기록");
            // 머리글 + 오늘 점검 2건 (40일 전 점검은 빠짐)
            assertThat(records.getLastRowNum()).isEqualTo(2);
            assertThat(records.getRow(1).getCell(2).getStringCellValue()).isEqualTo("FL-001");
            assertThat(records.getRow(1).getCell(8).getStringCellValue()).isEqualTo("불량");
            assertThat(records.getRow(1).getCell(9).getNumericCellValue()).isEqualTo(1.0);
            assertThat(records.getRow(2).getCell(8).getStringCellValue()).isEqualTo("양호");

            Sheet failed = workbook.getSheet("불량 항목");
            // 불량 항목은 FL-001 브레이크 1건
            assertThat(failed.getLastRowNum()).isEqualTo(1);
            assertThat(failed.getRow(1).getCell(6).getStringCellValue()).isEqualTo("브레이크");
            assertThat(failed.getRow(1).getCell(7).getStringCellValue()).isEqualTo("브레이크 밀림");
        }
    }

    @Test
    @DisplayName("협력사는 자기 회사 장비의 점검 기록만 받는다")
    void contractorExportsOnlyOwnCompany() throws Exception {
        try (Workbook workbook = download("/api/exports/inspections" + todayRange(), partnerToken)) {
            Sheet records = workbook.getSheet("점검 기록");
            assertThat(records.getLastRowNum()).isEqualTo(1);
            assertThat(records.getRow(1).getCell(2).getStringCellValue()).isEqualTo("FL-001");
        }
    }

    @Test
    @DisplayName("시작일이 끝일보다 늦거나 92일을 넘으면 400 JSON 에러")
    void rejectsInvalidPeriod() throws Exception {
        mockMvc.perform(get("/api/exports/inspections?from=" + today + "&to=" + today.minusDays(1))
                        .header("Authorization", "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_EXPORT_PERIOD"));
        // 92일은 되고 93일은 안 됨
        mockMvc.perform(get("/api/exports/inspections?from=" + today.minusDays(91) + "&to=" + today)
                        .header("Authorization", "Bearer " + inspectorToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/exports/inspections?from=" + today.minusDays(92) + "&to=" + today)
                        .header("Authorization", "Bearer " + inspectorToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("조치 현황 엑셀에는 기한 지난 일수가 들어가고, 한글 파일 이름이 UTF-8로 붙는다")
    void exportsActionsWithFileName() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/exports/actions")
                        .header("Authorization", "Bearer " + inspectorToken))
                .andExpect(status().isOk()).andReturn();
        // 한글이 깨지지 않게 filename*=UTF-8''... 형식
        assertThat(result.getResponse().getHeader("Content-Disposition"))
                .startsWith("attachment").contains("UTF-8''").contains(".xlsx");
        try (Workbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet actions = workbook.getSheet("조치 현황");
            assertThat(actions.getLastRowNum()).isEqualTo(1);
            assertThat(actions.getRow(1).getCell(2).getStringCellValue()).isEqualTo("FL-001");
            assertThat(actions.getRow(1).getCell(7).getStringCellValue()).isEqualTo("요청");
            assertThat(actions.getRow(1).getCell(10).getNumericCellValue()).isEqualTo(3.0);
        }
    }
}
