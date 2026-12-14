package com.safetylog.repository;

import com.safetylog.entity.Inspection;
import com.safetylog.entity.InspectionCycle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

// 점검 기록 조회·저장
public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    // 같은 장비·주기·기간에 이미 점검했는지 (화면 안내와 중복 저장 사전 차단용)
    boolean existsByEquipmentIdAndCycleAndPeriodKey(Long equipmentId, InspectionCycle cycle, String periodKey);

    // 장비의 점검 이력 (최신순, 점검자·점검표를 함께 가져와 목록에서 추가 쿼리가 안 나가게)
    @Query("""
            select i from Inspection i
            join fetch i.inspector
            join fetch i.template
            where i.equipment.id = :equipmentId
            order by i.inspectedAt desc, i.id desc
            """)
    List<Inspection> findHistory(@Param("equipmentId") Long equipmentId);

    // 점검 기록 상세 (권한 확인에 필요한 장비·반입 회사까지 함께)
    @Query("""
            select i from Inspection i
            join fetch i.equipment e
            join fetch e.ownerCompany
            join fetch i.inspector
            join fetch i.template
            where i.id = :id
            """)
    Optional<Inspection> findDetail(@Param("id") Long id);
}
