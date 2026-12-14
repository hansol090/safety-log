package com.safetylog.repository;

import com.safetylog.entity.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// 업로드 파일 정보 조회·저장
public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {

    // 저장 이름으로 찾기 (이미지 내려주기)
    Optional<StoredFile> findByFileKey(String fileKey);
}
