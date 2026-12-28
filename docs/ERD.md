# 안전일지 ERD (전체 설계)

> 1일 차에는 회사·사용자·토큰·파일 테이블(V1)만 만들고, 나머지는 기능을 만들 때마다 Flyway 파일을 하나씩 추가합니다.

```mermaid
erDiagram
    COMPANIES ||--o{ USERS : "소속"
    USERS ||--o{ REFRESH_TOKENS : "로그인 세션"
    USERS ||--o{ STORED_FILES : "업로드"

    SITES ||--o{ ZONES : "구역"
    EQUIPMENT_TYPES ||--o{ EQUIPMENT : "종류"
    SITES ||--o{ EQUIPMENT : "보유"
    EQUIPMENT_TYPES ||--o{ CHECKLIST_TEMPLATES : "장비 점검표"
    CHECKLIST_TEMPLATES ||--o{ CHECKLIST_ITEMS : "점검 항목"

    CHECKLIST_TEMPLATES ||--o{ INSPECTIONS : "사용"
    ZONES ||--o{ INSPECTIONS : "구역 점검"
    EQUIPMENT ||--o{ INSPECTIONS : "장비 점검"
    USERS ||--o{ INSPECTIONS : "점검자"
    INSPECTIONS ||--o{ INSPECTION_ANSWERS : "항목별 답"

    INSPECTION_ANSWERS ||--o| CORRECTIVE_ACTIONS : "부적합 → 조치"
    COMPANIES ||--o{ CORRECTIVE_ACTIONS : "담당 회사"
    CORRECTIVE_ACTIONS ||--o{ ACTION_HISTORIES : "상태 변경 이력"

    SITES ||--o{ RISK_ASSESSMENTS : "위험성평가"
    RISK_ASSESSMENTS ||--o{ RISK_ITEMS : "유해·위험요인"
    SITES ||--o{ TBM_LOGS : "TBM 일지"
    TBM_LOGS ||--o{ TBM_ATTENDEES : "참석자"
    USERS ||--o{ NOTIFICATIONS : "받는 사람"
    SITES ||--o{ NOTIFICATIONS : "사업장"

    COMPANIES {
        bigint id PK
        varchar name
        varchar type "PRIME / CONTRACTOR"
    }
    USERS {
        bigint id PK
        varchar email UK
        varchar role "ADMIN / INSPECTOR / CONTRACTOR"
        bigint company_id FK
    }
    EQUIPMENT {
        bigint id PK
        bigint type_id FK
        varchar manage_no UK "관리번호"
        varchar qr_token "QR용 무작위 토큰, 재발급 가능"
        varchar status "반입대기 / 사용가능 / 사용중지 / 반출"
        date legal_inspection_due "정기검사 만료일"
    }
    CHECKLIST_TEMPLATES {
        bigint id PK
        varchar target "ZONE / EQUIPMENT"
        bigint equipment_type_id FK "장비 점검표일 때"
        varchar cycle "ENTRY / DAILY / WEEKLY / MONTHLY"
    }
    INSPECTIONS {
        bigint id PK
        bigint template_id FK
        bigint zone_id FK "구역 점검일 때"
        bigint equipment_id FK "장비 점검일 때"
        varchar cycle "점검표 주기 복사"
        varchar period_key "2026-12-11 / 2026-W50 / 2026-12"
        varchar result "PASS / FAIL"
        timestamp inspected_at "서버 시계 기준"
    }
    INSPECTION_ANSWERS {
        bigint id PK
        bigint inspection_id FK
        int seq
        varchar content "점검 당시 항목 내용 복사"
        boolean ok
        varchar note "불량이면 필수"
        bigint photo_file_id FK "본인이 올린 사진만"
    }
    CORRECTIVE_ACTIONS {
        bigint id PK
        bigint answer_id FK "불량 항목 하나에 조치 하나"
        bigint equipment_id FK
        bigint assignee_company_id FK "장비를 반입한 회사"
        varchar status "REQUESTED / IN_PROGRESS / DONE / VERIFIED"
        date due_date "점검일 + 3일 (설정값)"
        varchar action_note "조치완료 때 필수"
        bigint version "낙관적 락"
    }
    ACTION_HISTORIES {
        bigint id PK
        bigint action_id FK
        varchar from_status
        varchar to_status
        bigint changed_by FK
    }
    RISK_ITEMS {
        bigint id PK
        varchar task "작업"
        varchar hazard "위험 요인"
        int frequency "빈도 1~5"
        int severity "강도 1~4"
        int score "빈도 x 강도"
        varchar level "LOW / MEDIUM / HIGH / VERY_HIGH"
        varchar measure "보통 이상이면 필수"
        int residual_score "대책 후 점수, 원래보다 낮아야 함"
    }
    TBM_LOGS {
        bigint id PK
        bigint company_id FK "작성자 회사"
        bigint leader_id FK "진행자"
        date work_date "서버 기준 오늘"
        varchar work_content
        varchar hazards "위험 요인과 대책"
    }
    TBM_ATTENDEES {
        bigint id PK
        varchar name
        varchar company_name "이름+소속 중복 불가"
    }
    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        varchar type "MISSED_INSPECTION"
        bigint site_id FK
        varchar period_key "같은 사람·종류·사업장·기간은 한 번"
        varchar title
        varchar message
        timestamp read_at "안 읽었으면 비어 있음"
    }
```

## 핵심 규칙

| 규칙 | 구현 방법 |
|---|---|
| 같은 장비·같은 주기·같은 기간 점검은 한 번만 | `UNIQUE (equipment_id, cycle, period_key)`, 점검 날짜는 서버 시계로만 결정 |
| 같은 장비에 점검 두 건이 동시에 저장됨 | 점검할 때마다 장비 `@Version`을 올려 늦은 쪽은 409 |
| 점검표가 바뀌어도 과거 기록은 그대로 | 점검표는 수정 없이 새로 만들고, 답에 항목 내용을 복사 |
| 반입 점검을 통과해야 장비 사용 가능 | 장비 상태 전이 규칙 (반입대기 → 사용가능 / 부적합 시 사용중지), 반입 점검은 원청만 |
| 정기 점검은 사용 가능 장비만, 불량이면 사용 중지 | 상태별 점검 가능 여부 검사, 아니면 409 |
| 조치 상태는 정해진 순서로만 변경 | 요청 → 조치중 → 조치완료 → 확인완료, 반려(사유 필수)만 조치완료 → 조치중, 그 외는 409 |
| 착수·조치완료는 담당 회사, 확인·반려는 원청 | 서비스에서 회사·역할 검사, 아니면 403 |
| 장비 조치가 모두 확인완료되면 장비 복구 | 남은 조치 수가 0이면 사용 중지 → 사용 가능 |
| 두 사람이 동시에 같은 조치를 처리 | `@Version` 낙관적 락 |
| 상태 변경 이력은 수정·삭제 불가 | `@Immutable` 엔티티 + 저장·조회만 있는 저장소 (삭제 메서드 없음) |
| TBM은 작업 당일에만 기록 | 작업일은 서버 시계로 정하고, 지난 TBM은 참석자 추가도 409 |
| 위험성 '보통' 이상은 감소 대책 필수 | 빈도×강도로 등급 계산, 대책 후 점수가 원래보다 낮지 않으면 400 |
| 협력사는 자기 회사 조치만 조회 | 조회 쿼리에 회사 ID 조건, 남의 것은 404 |
| 같은 구역·같은 주기·같은 기간 점검은 한 번만 | `UNIQUE (zone_id, cycle, period_key)`, 구역 점검은 원청(관리자·점검자)만 |
| 구역 점검표는 주기마다 사용 중인 것 하나 | 만들 때 같은 주기 사용 중 구역 점검표가 있으면 409 |
| 미점검 알림은 같은 사람에게 하루 한 번 | `UNIQUE (user_id, type, site_id, period_key)` + 만들기 전 확인, 예약 작업을 다시 돌려도 중복 없음 |
| 알림은 본인 것만 | 토큰의 사용자 ID로만 조회, 남의 알림은 404 |
