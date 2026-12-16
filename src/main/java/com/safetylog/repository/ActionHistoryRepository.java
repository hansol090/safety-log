package com.safetylog.repository;

import com.safetylog.entity.ActionHistory;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

// 조치 이력 저장소: 저장과 조회만 열어 둠 (삭제 메서드가 아예 없어서 코드로 지울 수 없음)
public interface ActionHistoryRepository extends Repository<ActionHistory, Long> {

    // 이력 한 줄 추가
    ActionHistory save(ActionHistory history);

    // 조치의 이력 (오래된 순, 바꾼 사람까지 함께)
    @Query("""
            select h from ActionHistory h
            join fetch h.changedBy
            where h.action.id = :actionId
            order by h.id asc
            """)
    List<ActionHistory> findByActionId(@Param("actionId") Long actionId);
}
