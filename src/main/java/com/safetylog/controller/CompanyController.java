package com.safetylog.controller;

import com.safetylog.dto.CompanyResponse;
import com.safetylog.repository.CompanyRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 회사(원청·협력사) 관리 API — 관리자 전용
@Tag(name = "회사", description = "원청·협력사 목록 (관리자 전용)")
@RestController
@RequestMapping("/api/companies")
public class CompanyController {

    // 회사 조회
    private final CompanyRepository companyRepository;

    public CompanyController(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    // 회사 목록: 조치를 할당하거나 장비를 직접 등록할 때 고르는 목록이라 원청(관리자·점검자)만 볼 수 있음
    @Operation(summary = "회사 목록", description = "원청(관리자·점검자)만 호출할 수 있습니다. 협력사는 403.")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSPECTOR')")
    @Transactional(readOnly = true)
    public List<CompanyResponse> list() {
        // 이름순으로 조회해 응답 형태로 변환
        return companyRepository.findAllByOrderByNameAsc().stream()
                .map(CompanyResponse::from)
                .toList();
    }
}
