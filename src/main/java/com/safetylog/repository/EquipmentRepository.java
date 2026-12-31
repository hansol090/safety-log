package com.safetylog.repository;

import com.safetylog.entity.Equipment;
import com.safetylog.entity.EquipmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

// 장비 대장 조회·저장
public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    // 관리번호가 이미 있는지
    boolean existsByManageNo(String manageNo);

    // 다른 장비가 이 관리번호를 쓰고 있는지 (재신청 때 자기 자신은 빼고 확인)
    boolean existsByManageNoAndIdNot(String manageNo, Long id);

    // 관리번호로 찾기 (QR에 관리번호를 담아 장비를 찾을 때)
    Optional<Equipment> findByManageNo(String manageNo);

    // 장비 목록 (조건이 null이면 그 조건은 무시)
    // 종류·사업장·반입 회사를 join fetch로 함께 가져와, 목록에서 이름을 표시할 때 장비 수만큼 쿼리가 더 나가지 않게 함(N+1 방지)
    // ownerCompanyId: 협력사 담당자는 자기 회사 장비만 보도록 서비스에서 넣어 줌
    @Query("""
            select e from Equipment e
            join fetch e.type
            join fetch e.site
            join fetch e.ownerCompany
            where (:siteId is null or e.site.id = :siteId)
              and (:status is null or e.status = :status)
              and (:typeId is null or e.type.id = :typeId)
              and (:ownerCompanyId is null or e.ownerCompany.id = :ownerCompanyId)
            order by e.id desc
            """)
    List<Equipment> search(@Param("siteId") Long siteId,
                           @Param("status") EquipmentStatus status,
                           @Param("typeId") Long typeId,
                           @Param("ownerCompanyId") Long ownerCompanyId);

    // 대시보드용 장비 목록 (반출 제외, 사업장·회사 조건이 null이면 건너뜀, 종류·반입 회사까지 한 번에)
    @Query("""
            select e from Equipment e
            join fetch e.type
            join fetch e.ownerCompany
            where e.status <> :removed
              and (:siteId is null or e.site.id = :siteId)
              and (:companyId is null or e.ownerCompany.id = :companyId)
            """)
    List<Equipment> findForDashboard(@Param("siteId") Long siteId, @Param("companyId") Long companyId,
                                     @Param("removed") EquipmentStatus removed);

    // QR 토큰으로 장비 찾기 (화면에 보여 줄 사업장·종류·반입 회사까지 한 번에)
    @Query("""
            select e from Equipment e
            join fetch e.site
            join fetch e.type
            join fetch e.ownerCompany
            where e.qrToken = :token
            """)
    Optional<Equipment> findByQrToken(@Param("token") String token);
}
