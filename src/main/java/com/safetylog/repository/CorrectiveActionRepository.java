package com.safetylog.repository;

import java.time.LocalDate;
import com.safetylog.dto.StatusCount;
import com.safetylog.entity.ActionStatus;
import com.safetylog.entity.CorrectiveAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

// 조치 요청 조회·저장
public interface CorrectiveActionRepository extends JpaRepository<CorrectiveAction, Long> {

    // 조치 목록 (조건이 null이면 건너뜀, 기한이 가까운 순)
    @Query("""
            select a from CorrectiveAction a
            join fetch a.equipment e
            join fetch a.assigneeCompany
            join fetch a.answer
            where (:companyId is null or a.assigneeCompany.id = :companyId)
              and (:status is null or a.status = :status)
              and (:equipmentId is null or e.id = :equipmentId)
            order by a.dueDate asc, a.id asc
            """)
    List<CorrectiveAction> search(@Param("companyId") Long companyId,
                                  @Param("status") ActionStatus status,
                                  @Param("equipmentId") Long equipmentId);

    // 조치 상세 (불량 항목과 점검 기록까지 함께)
    @Query("""
            select a from CorrectiveAction a
            join fetch a.equipment
            join fetch a.assigneeCompany
            join fetch a.answer an
            join fetch an.inspection
            where a.id = :id
            """)
    Optional<CorrectiveAction> findDetail(@Param("id") Long id);

    // 장비에 아직 확인완료되지 않은 조치가 몇 건인지 (0건이면 장비 복구)
    long countByEquipmentIdAndStatusNot(Long equipmentId, ActionStatus status);

    // 끝나지 않은 조치의 상태별 건수 (회사·사업장 조건이 null이면 건너뜀)
    @Query("""
            select new com.safetylog.dto.StatusCount(a.status, count(a))
            from CorrectiveAction a
            where a.status <> :verified
              and (:companyId is null or a.assigneeCompany.id = :companyId)
              and (:siteId is null or a.equipment.site.id = :siteId)
            group by a.status
            """)
    List<StatusCount> countOpenByStatus(@Param("companyId") Long companyId, @Param("siteId") Long siteId,
                                        @Param("verified") ActionStatus verified);

    // 기한이 지난 조치 (확인완료 제외, 기한이 오래된 순)
    @Query("""
            select a from CorrectiveAction a
            join fetch a.equipment e
            join fetch a.assigneeCompany
            join fetch a.answer
            where a.status <> :verified
              and a.dueDate < :today
              and (:companyId is null or a.assigneeCompany.id = :companyId)
              and (:siteId is null or e.site.id = :siteId)
            order by a.dueDate asc, a.id asc
            """)
    List<CorrectiveAction> findOverdue(@Param("companyId") Long companyId, @Param("siteId") Long siteId,
                                       @Param("today") LocalDate today, @Param("verified") ActionStatus verified);

    // 엑셀용 조치 목록 (사업장·회사·상태 조건이 null이면 건너뜀, 기한이 가까운 순)
    @Query("""
            select a from CorrectiveAction a
            join fetch a.equipment e
            join fetch e.type
            join fetch e.site s
            join fetch a.assigneeCompany
            join fetch a.answer
            where (:siteId is null or s.id = :siteId)
              and (:companyId is null or a.assigneeCompany.id = :companyId)
              and (:status is null or a.status = :status)
            order by a.dueDate asc, a.id asc
            """)
    List<CorrectiveAction> findForExport(@Param("siteId") Long siteId, @Param("companyId") Long companyId,
                                         @Param("status") ActionStatus status);
}
