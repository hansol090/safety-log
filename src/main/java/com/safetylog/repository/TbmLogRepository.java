package com.safetylog.repository;

import com.safetylog.entity.TbmLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// TBM 일지 조회·저장
public interface TbmLogRepository extends JpaRepository<TbmLog, Long> {

    // 기간별 TBM 목록 (사업장·회사 조건이 null이면 건너뜀, 최신순, 참석자 수를 위해 참석자까지 한 번에)
    @Query("""
            select distinct t from TbmLog t
            join fetch t.site
            join fetch t.company
            join fetch t.leader
            left join fetch t.zone
            left join fetch t.attendees
            where t.workDate between :from and :to
              and (:siteId is null or t.site.id = :siteId)
              and (:companyId is null or t.company.id = :companyId)
            order by t.workDate desc, t.id desc
            """)
    List<TbmLog> search(@Param("siteId") Long siteId, @Param("companyId") Long companyId,
                        @Param("from") LocalDate from, @Param("to") LocalDate to);

    // TBM 상세 (권한 확인에 필요한 회사와 작성자까지 함께)
    @Query("""
            select t from TbmLog t
            join fetch t.site
            join fetch t.company
            join fetch t.leader
            left join fetch t.zone
            where t.id = :id
            """)
    Optional<TbmLog> findDetail(@Param("id") Long id);
}
