package com.safetylog.repository;

import com.safetylog.entity.Zone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// 구역 조회·저장
public interface ZoneRepository extends JpaRepository<Zone, Long> {

    // 사업장의 구역 목록 (이름순)
    List<Zone> findBySiteIdOrderByNameAsc(Long siteId);

    // 같은 사업장에 같은 이름의 구역이 있는지
    boolean existsBySiteIdAndName(Long siteId, String name);
}
