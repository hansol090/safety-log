package com.safetylog.entity;

// 사용자 역할: 무엇을 볼 수 있고 무엇을 할 수 있는지 정함
public enum Role {
    // 안전관리자: 사업장·점검표·장비 관리, 조치 확인·종결, 위험성평가, 대시보드
    ADMIN,
    // 점검자(관리감독자): 구역·장비 점검 작성, TBM 작성
    INSPECTOR,
    // 협력사 담당자: 자기 회사에 배정된 조치만 보고 조치 완료를 요청
    CONTRACTOR
}
