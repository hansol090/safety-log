package com.safetylog.repository;

import java.util.Collection;
import com.safetylog.dto.DoneInspection;
import com.safetylog.entity.Inspection;
import com.safetylog.entity.InspectionAnswer;
import com.safetylog.entity.InspectionCycle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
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

    // 점검 기록 상세 (권한 확인에 필요한 장비·반입 회사까지 함께, 구역 점검이면 장비 대신 구역)
    @Query("""
            select i from Inspection i
            left join fetch i.equipment e
            left join fetch e.ownerCompany
            left join fetch i.zone
            join fetch i.inspector
            join fetch i.template
            where i.id = :id
            """)
    Optional<Inspection> findDetail(@Param("id") Long id);

    // 이번 기간에 점검을 마친 (장비, 주기) 목록 (일일·주간·월간 기간 키는 모양이 서로 달라 한 번에 조회 가능)
    @Query("""
            select new com.safetylog.dto.DoneInspection(i.equipment.id, i.cycle)
            from Inspection i
            where i.equipment is not null
              and i.cycle in :cycles
              and i.periodKey in :periodKeys
            """)
    List<DoneInspection> findDone(@Param("cycles") Collection<InspectionCycle> cycles,
                                  @Param("periodKeys") Collection<String> periodKeys);

    // 장비 한 대의 이번 기간 점검 완료 목록 (QR 화면용)
    @Query("""
            select new com.safetylog.dto.DoneInspection(i.equipment.id, i.cycle)
            from Inspection i
            where i.equipment.id = :equipmentId
              and i.cycle in :cycles
              and i.periodKey in :periodKeys
            """)
    List<DoneInspection> findDoneForEquipment(@Param("equipmentId") Long equipmentId,
                                              @Param("cycles") Collection<InspectionCycle> cycles,
                                              @Param("periodKeys") Collection<String> periodKeys);

    // 엑셀용 점검 기록 (기간·사업장·회사 조건, 표에 쓸 장비·종류·회사·사업장·점검자를 한 번에 가져옴)
    @Query("""
            select i from Inspection i
            join fetch i.equipment e
            join fetch e.type
            join fetch e.ownerCompany
            join fetch e.site s
            join fetch i.inspector
            where i.inspectedAt >= :start and i.inspectedAt < :end
              and (:siteId is null or s.id = :siteId)
              and (:companyId is null or e.ownerCompany.id = :companyId)
            order by i.inspectedAt asc, i.id asc
            """)
    List<Inspection> findForExport(@Param("siteId") Long siteId, @Param("companyId") Long companyId,
                                   @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    // 엑셀용 불량 항목 (위와 같은 조건, 점검 기록 하나당 쿼리가 따로 나가지 않게 한 번에)
    @Query("""
            select a from InspectionAnswer a
            join fetch a.inspection i
            join i.equipment e
            where a.ok = false
              and i.inspectedAt >= :start and i.inspectedAt < :end
              and (:siteId is null or e.site.id = :siteId)
              and (:companyId is null or e.ownerCompany.id = :companyId)
            order by i.inspectedAt asc, i.id asc, a.seq asc
            """)
    List<InspectionAnswer> findFailedAnswersForExport(@Param("siteId") Long siteId,
                                                      @Param("companyId") Long companyId,
                                                      @Param("start") LocalDateTime start,
                                                      @Param("end") LocalDateTime end);

    // 같은 구역·주기·기간에 이미 점검했는지 (구역 점검 중복 사전 차단)
    boolean existsByZoneIdAndCycleAndPeriodKey(Long zoneId, InspectionCycle cycle, String periodKey);

    // 구역의 점검 이력 (최신순)
    @Query("""
            select i from Inspection i
            join fetch i.inspector
            join fetch i.template
            join fetch i.zone
            where i.zone.id = :zoneId
            order by i.inspectedAt desc, i.id desc
            """)
    List<Inspection> findZoneHistory(@Param("zoneId") Long zoneId);

    // 이번 기간에 점검을 마친 구역 ID 목록 (미점검 알림용)
    @Query("""
            select i.zone.id from Inspection i
            where i.zone is not null and i.cycle = :cycle and i.periodKey = :periodKey
            """)
    List<Long> findDoneZoneIds(@Param("cycle") InspectionCycle cycle, @Param("periodKey") String periodKey);
}
