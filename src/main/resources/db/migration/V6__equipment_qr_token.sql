-- V6: 장비 QR 토큰 (QR에는 장비 ID 대신 추측할 수 없는 무작위 값을 넣음)

-- 토큰 컬럼 (이전에 등록된 장비는 비어 있다가, QR을 처음 만들 때 발급)
ALTER TABLE equipment ADD COLUMN qr_token VARCHAR(32);

-- 토큰은 장비마다 달라야 함 (비어 있는 값은 여러 개 있어도 됨)
ALTER TABLE equipment ADD CONSTRAINT uk_equipment_qr_token UNIQUE (qr_token);
