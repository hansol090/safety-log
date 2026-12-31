// 서버의 영어 값(enum)을 화면에 보일 한글로

// 역할
export const roleLabel = { ADMIN: '관리자', INSPECTOR: '점검자', CONTRACTOR: '협력사' }

// 점검 주기
export const cycleLabel = { ENTRY: '반입', DAILY: '일일', WEEKLY: '주간', MONTHLY: '월간' }

// 장비 상태
export const equipmentStatusLabel = {
  APPROVAL_PENDING: '승인 대기',
  REJECTED: '반려',
  PENDING_ENTRY: '반입 대기',
  AVAILABLE: '사용 가능',
  SUSPENDED: '사용 중지',
}

// 장비 승인 이력
export const approvalActionLabel = {
  REQUESTED: '등록 신청',
  RESUBMITTED: '재신청',
  APPROVED: '승인',
  REJECTED: '반려',
  REGISTERED: '원청 직접 등록',
}

// 조치 상태
export const actionStatusLabel = {
  UNASSIGNED: '미할당',
  REQUESTED: '요청',
  IN_PROGRESS: '조치중',
  DONE: '조치완료',
  VERIFIED: '확인완료',
}

// 위험성평가 상태
export const riskStatusLabel = { SUBMITTED: '승인 대기', REJECTED: '반려', APPROVED: '승인' }

// 위험성 등급
export const riskLevelLabel = { LOW: '낮음', MEDIUM: '보통', HIGH: '높음', VERY_HIGH: '매우 높음' }

// 점수(빈도×강도) → 등급 (서버 RiskLevel.of와 같은 기준: 15↑ 매우 높음, 8↑ 높음, 4↑ 보통)
export function riskLevelOf(score) {
  if (score >= 15) return 'VERY_HIGH'
  if (score >= 8) return 'HIGH'
  if (score >= 4) return 'MEDIUM'
  return 'LOW'
}

// 날짜·시각 보기 좋게 (2026-12-30T09:05:00 → 2026-12-30 09:05)
export function formatTime(t) {
  return t ? t.replace('T', ' ').slice(0, 16) : ''
}

// 오늘 날짜 (yyyy-mm-dd, 브라우저 시간 기준)
export function todayString() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
