-- V10: 조치 할당 (점검 불량은 미할당으로 쌓이고, 원청이 담당 회사·기한·지시사항을 정해 할당)

-- 미할당(UNASSIGNED) 상태 추가
ALTER TABLE corrective_actions DROP CONSTRAINT ck_actions_status;
ALTER TABLE corrective_actions ADD CONSTRAINT ck_actions_status
    CHECK (status IN ('UNASSIGNED', 'REQUESTED', 'IN_PROGRESS', 'DONE', 'VERIFIED'));

-- 미할당일 때는 담당 회사·기한이 아직 없음
ALTER TABLE corrective_actions ALTER COLUMN assignee_company_id DROP NOT NULL;
ALTER TABLE corrective_actions ALTER COLUMN due_date DROP NOT NULL;

-- 구역 점검 불량도 조치 대상: 장비 또는 구역 중 하나
ALTER TABLE corrective_actions ALTER COLUMN equipment_id DROP NOT NULL;
ALTER TABLE corrective_actions ADD COLUMN zone_id BIGINT;
ALTER TABLE corrective_actions ADD CONSTRAINT fk_actions_zone FOREIGN KEY (zone_id) REFERENCES zones (id);
ALTER TABLE corrective_actions ADD CONSTRAINT ck_actions_target CHECK (
    (equipment_id IS NOT NULL AND zone_id IS NULL) OR (equipment_id IS NULL AND zone_id IS NOT NULL));

-- 할당 정보: 지시사항, 할당한 사람, 할당 시각
ALTER TABLE corrective_actions ADD COLUMN instruction VARCHAR(500);
ALTER TABLE corrective_actions ADD COLUMN assigned_by BIGINT;
ALTER TABLE corrective_actions ADD COLUMN assigned_at TIMESTAMP(6);
ALTER TABLE corrective_actions ADD CONSTRAINT fk_actions_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id);

-- 미할당 목록 조회용
CREATE INDEX idx_actions_status ON corrective_actions (status);
