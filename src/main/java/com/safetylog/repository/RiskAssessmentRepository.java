package com.safetylog.repository;

import com.safetylog.entity.RiskAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

// 위험성평가 조회·저장
public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {

    // 평가 목록 (사업장이 null이면 전체, 최신순, 등급별 개수를 위해 항목까지 한 번에)
    @Query("""
            select distinct r from RiskAssessment r
            join fetch r.site
            join fetch r.assessor
            left join fetch r.zone
            left join fetch r.items
            where (:siteId is null or r.site.id = :siteId)
            order by r.assessedOn desc, r.id desc
            """)
    List<RiskAssessment> search(@Param("siteId") Long siteId);

    // 평가 상세
    @Query("""
            select r from RiskAssessment r
            join fetch r.site
            join fetch r.assessor
            left join fetch r.zone
            where r.id = :id
            """)
    Optional<RiskAssessment> findDetail(@Param("id") Long id);
}
