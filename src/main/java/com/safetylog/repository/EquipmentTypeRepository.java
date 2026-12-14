package com.safetylog.repository;

import com.safetylog.entity.EquipmentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// 장비 종류 조회·저장
public interface EquipmentTypeRepository extends JpaRepository<EquipmentType, Long> {

    // 이름순 전체 목록
    List<EquipmentType> findAllByOrderByNameAsc();

    // 같은 이름이 있는지
    boolean existsByName(String name);
}
