package com.safetylog.controller;

import com.safetylog.entity.*;
import com.safetylog.repository.CompanyRepository;
import com.safetylog.repository.UserRepository;
import com.safetylog.service.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 이미지 업로드 테스트: 화면이 사진을 붙일 수 있게 ID를 돌려주는지, 이미지가 아니면 거절하는지
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FileApiTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtService jwtService;

    // PNG 파일 앞부분 8바이트 (서버는 확장자가 아니라 이 내용으로 이미지인지 판별)
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    @Test
    @DisplayName("이미지를 올리면 ID와 주소를 돌려주고, 이미지가 아니면 415")
    void uploadReturnsIdAndRejectsNonImage() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Company company = companyRepository.save(new Company("가상 공장", CompanyType.PRIME));
        String token = jwtService.generateToken(
                userRepository.save(new User("점검자", "inspector@test.com", "x", Role.INSPECTOR, company)));

        mockMvc.perform(multipart("/api/files").file(new MockMultipartFile("file", "현장.png", "image/png", PNG))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.startsWith("/api/files/")));

        // 확장자만 png이고 내용은 글자 → 415
        mockMvc.perform(multipart("/api/files")
                        .file(new MockMultipartFile("file", "가짜.png", "image/png", "hello".getBytes()))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnsupportedMediaType());
    }
}
