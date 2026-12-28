package com.safetylog.dto;

// 이미지 업로드 결과 (예: {"id": 7, "url": "/api/files/3f9a...png", "originalName": "캡처.png", "size": 52341})
public record FileUploadResponse(
        // 파일 ID (점검 항목·조치에 사진을 붙일 때 photoFileId로 보냄)
        Long id,
        // 본문에 넣을 주소 (같은 사이트 기준 상대 주소)
        String url,
        // 원래 파일 이름 (Markdown 대체 글자로 사용)
        String originalName,
        // 바이트 크기
        long size) {
}
