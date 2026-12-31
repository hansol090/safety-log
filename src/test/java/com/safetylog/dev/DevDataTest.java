package com.safetylog.dev;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 샘플 데이터 테스트: 엔티티 규칙을 지키며 들어가고, 샘플 계정으로 로그인해 대시보드를 볼 수 있는지
// (테스트가 끝나면 되돌려서 다른 테스트에 영향 없음)
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DevDataTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private DevData devData;

    @Test
    @DisplayName("샘플 데이터를 넣으면 관리자 계정으로 로그인해 대시보드를 볼 수 있다")
    void seedAndLogin() throws Exception {
        devData.seed();
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + DevData.ADMIN_EMAIL + "\",\"password\":\"dev1234!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        // 기한이 아직 안 지난 조치 1건(요청), 미할당 조치 1건, 사용 중지 장비 1대
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openActions.REQUESTED").value(1))
                .andExpect(jsonPath("$.openActions.UNASSIGNED").value(1))
                .andExpect(jsonPath("$.equipmentStatus.SUSPENDED").value(1));
    }
}
