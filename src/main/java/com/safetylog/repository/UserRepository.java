package com.safetylog.repository;

import com.safetylog.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // 이메일로 사용자 조회
    Optional<User> findByEmail(String email);

    // 이메일 중복 여부 확인
    boolean existsByEmail(String email);

    // 여러 회사의 사용자 (미점검 알림 받는 사람 찾기)
    List<User> findByCompanyIdIn(Collection<Long> companyIds);
}
