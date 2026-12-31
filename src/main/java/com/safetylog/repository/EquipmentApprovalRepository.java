package com.safetylog.repository;

import com.safetylog.entity.EquipmentApproval;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

// 장비 승인 이력 저장소: 저장과 조회만 열어 둠 (삭제 메서드가 없어서 코드로 지울 수 없음)
public interface EquipmentApprovalRepository extends Repository<EquipmentApproval, Long> {

    // 이력 한 줄 추가
    EquipmentApproval save(EquipmentApproval approval);

    // 장비의 이력 (오래된 순, 처리한 사람까지 함께)
    @Query("""
            select a from EquipmentApproval a
            join fetch a.actedBy
            where a.equipment.id = :equipmentId
            order by a.id asc
            """)
    List<EquipmentApproval> findByEquipmentId(@Param("equipmentId") Long equipmentId);
}
