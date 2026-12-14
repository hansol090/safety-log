package com.safetylog.controller;

import com.safetylog.entity.Company;
import com.safetylog.entity.CompanyType;
import com.safetylog.entity.Role;
import com.safetylog.entity.User;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 인증·권한 흐름 테스트: 로그인 → 역할이 담긴 토큰 → 역할별 접근 허용/거절, 실패 잠금, 토큰 재발급
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthApiTest {

    // 리프레시 토큰 쿠키 이름
    private static final String COOKIE = AuthController.REFRESH_COOKIE;

    // 테스트 계정 공통 비밀번호
    private static final String PASSWORD = "password123";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        // 원청·협력사와 역할별 계정 준비 (공개 회원가입이 없으므로 저장소로 직접 만듦)
        Company prime = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        Company contractor = companyRepository.save(new Company("가상 설비", CompanyType.CONTRACTOR));
        userRepository.save(new User("관리자", "admin@test.com", passwordEncoder.encode(PASSWORD), Role.ADMIN, prime));
        userRepository.save(new User("협력사", "partner@test.com", passwordEncoder.encode(PASSWORD), Role.CONTRACTOR, contractor));
    }

    // 로그인해서 응답 전체를 돌려주는 도우미
    private MvcResult login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"))
                .andReturn();
    }

    // 로그인 후 액세스 토큰만 꺼내는 도우미
    private String tokenOf(String email) throws Exception {
        MvcResult result = login(email, PASSWORD);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    @Test
    @DisplayName("로그인하면 역할·회사 이름과 토큰을 주고, 리프레시 토큰은 쿠키로 준다")
    void loginReturnsRoleAndCompany() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"ADMIN@test.com\", \"password\": \"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.companyName").value("가상 공장"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(cookie().httpOnly(COOKIE, true));
    }

    @Test
    @DisplayName("비밀번호가 틀리면 401")
    void wrongPassword() throws Exception {
        assertThat(login("admin@test.com", "wrong-password").getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("토큰 없이 보호된 API를 부르면 401")
    void noTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/companies"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("관리자는 회사 목록을 볼 수 있다")
    void adminCanListCompanies() throws Exception {
        mockMvc.perform(get("/api/companies")
                        .header("Authorization", "Bearer " + tokenOf("admin@test.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("협력사 담당자가 관리자 전용 API를 부르면 403")
    void contractorIsForbidden() throws Exception {
        mockMvc.perform(get("/api/companies")
                        .header("Authorization", "Bearer " + tokenOf("partner@test.com")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("리프레시 토큰으로 새 액세스 토큰을 받고, 쓴 리프레시 토큰은 다시 쓸 수 없다")
    void refreshRotates() throws Exception {
        // 로그인해서 리프레시 토큰 쿠키 꺼내기
        String refresh = login("admin@test.com", PASSWORD).getResponse().getCookie(COOKIE).getValue();

        // 첫 재발급은 성공 (역할도 그대로 담겨 옴)
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, refresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // 같은 토큰으로 다시 재발급하면 거절 (한 번 쓰면 폐기되는 회전 방식)
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, refresh)))
                .andExpect(status().isUnauthorized());
    }
}
