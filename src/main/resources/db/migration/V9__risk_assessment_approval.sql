-- V9: 위험성평가 작성 → 원청 승인 흐름 (협력사도 작성, 원청이 승인해야 모두에게 공유)

-- 작성 회사 (기존 평가는 평가자의 소속 회사로 채움)
ALTER TABLE risk_assessments ADD COLUMN company_id BIGINT;
UPDATE risk_assessments SET company_id = (SELECT u.company_id FROM users u WHERE u.id = risk_assessments.assessor_id);
ALTER TABLE risk_assessments ALTER COLUMN company_id SET NOT NULL;
ALTER TABLE risk_assessments ADD CONSTRAINT fk_risk_company FOREIGN KEY (company_id) REFERENCES companies (id);

-- 상태: SUBMITTED(승인 대기) / REJECTED(반려) / APPROVED(승인) — 기존 평가는 원청이 쓴 것이라 승인으로
ALTER TABLE risk_assessments ADD COLUMN status VARCHAR(20) DEFAULT 'APPROVED' NOT NULL;
ALTER TABLE risk_assessments ADD CONSTRAINT ck_risk_status CHECK (status IN ('SUBMITTED', 'REJECTED', 'APPROVED'));

-- 마지막 검토: 누가, 언제, 의견(반려 사유)
ALTER TABLE risk_assessments ADD COLUMN reviewed_by BIGINT;
ALTER TABLE risk_assessments ADD COLUMN reviewed_at TIMESTAMP(6);
ALTER TABLE risk_assessments ADD COLUMN review_comment VARCHAR(500);
ALTER TABLE risk_assessments ADD CONSTRAINT fk_risk_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id);

-- 낙관적 락 버전 (두 사람이 동시에 승인·반려하면 한 명만 성공)
ALTER TABLE risk_assessments ADD COLUMN version BIGINT DEFAULT 0 NOT NULL;

-- 승인 대기 목록·회사별 조회용
CREATE INDEX idx_risk_status ON risk_assessments (status);
CREATE INDEX idx_risk_company ON risk_assessments (company_id);
