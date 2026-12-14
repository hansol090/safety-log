package com.safetylog.repository;

import com.safetylog.entity.Site;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// 사업장 조회·저장
public interface SiteRepository extends JpaRepository<Site, Long> {

    // 등록순 전체 목록
    List<Site> findAllByOrderByIdAsc();
}
