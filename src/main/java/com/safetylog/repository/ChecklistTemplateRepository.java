package com.safetylog.repository;

import com.safetylog.dto.ActiveTemplateKey;
import com.safetylog.entity.ChecklistTemplate;
import com.safetylog.entity.InspectionCycle;
import com.safetylog.entity.InspectionTarget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

// 점검표 조회·저장
public interface ChecklistTemplateRepository extends JpaRepository<ChecklistTemplate, Long> {

    // 같은 장비 종류·주기에 사용 중인 점검표가 있는지 (장비 점검표는 조합당 하나만 사용)
    boolean existsByEquipmentTypeIdAndCycleAndActiveTrue(Long equipmentTypeId, InspectionCycle cycle);

    // 장비 종류·주기로 사용 중인 점검표 찾기 (3일 차: 장비를 찍으면 이 점검표로 점검)
    Optional<ChecklistTemplate> findByEquipmentTypeIdAndCycleAndActiveTrue(Long equipmentTypeId, InspectionCycle cycle);

    // 점검표 목록 (조건이 null이면 무시), 장비 종류는 join fetch로 함께 가져옴
    // 항목은 목록에서 개수만 쓰므로 지연 로딩 + batch fetch(100개씩 IN 조회)로 가져옴
    @Query("""
            select t from ChecklistTemplate t
            left join fetch t.equipmentType
            where (:target is null or t.target = :target)
              and (:cycle is null or t.cycle = :cycle)
              and (:active is null or t.active = :active)
            order by t.id desc
            """)
    List<ChecklistTemplate> search(@Param("target") InspectionTarget target,
                                   @Param("cycle") InspectionCycle cycle,
                                   @Param("active") Boolean active);

    // 사용 중인 장비 점검표의 (장비 종류, 주기) 목록
    @Query("""
            select new com.safetylog.dto.ActiveTemplateKey(t.equipmentType.id, t.cycle)
            from ChecklistTemplate t
            where t.active = true and t.equipmentType is not null
            """)
    List<ActiveTemplateKey> findActiveEquipmentKeys();

    // 장비 종류의 사용 중인 점검표 (QR 화면에서 주기별로 보여 줌)
    List<ChecklistTemplate> findByEquipmentTypeIdAndActiveTrue(Long equipmentTypeId);

    // 대상·주기로 사용 중인 점검표 찾기 (구역 점검표는 장비 종류가 없어 대상으로 찾음)
    Optional<ChecklistTemplate> findByTargetAndCycleAndActiveTrue(InspectionTarget target, InspectionCycle cycle);

    // 대상·주기에 사용 중인 점검표가 있는지 (구역 점검표도 주기마다 하나만 사용)
    boolean existsByTargetAndCycleAndActiveTrue(InspectionTarget target, InspectionCycle cycle);
}
