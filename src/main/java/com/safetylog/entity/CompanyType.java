package com.safetylog.entity;

// 회사 구분: 사업장을 운영하는 원청인지, 작업을 맡은 협력사인지
public enum CompanyType {
    // 원청 (사업장을 운영하는 회사)
    PRIME,
    // 협력사 (조치·작업을 맡는 회사)
    CONTRACTOR
}
