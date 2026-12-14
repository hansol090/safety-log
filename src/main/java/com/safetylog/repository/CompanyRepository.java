package com.safetylog.repository;

import com.safetylog.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// 회사(원청·협력사) 조회·저장
public interface CompanyRepository extends JpaRepository<Company, Long> {

    // 이름순 전체 목록
    List<Company> findAllByOrderByNameAsc();
}
