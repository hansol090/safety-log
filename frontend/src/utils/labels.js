// 서버의 영어 값(enum)을 화면에 보일 한글로

// 역할
export const roleLabel = { ADMIN: '관리자', INSPECTOR: '점검자', CONTRACTOR: '협력사' }

// 점검 주기
export const cycleLabel = { ENTRY: '반입', DAILY: '일일', WEEKLY: '주간', MONTHLY: '월간' }

// 장비 상태
export const equipmentStatusLabel = {
  PENDING_ENTRY: '반입 대기',
  AVAILABLE: '사용 가능',
  SUSPENDED: '사용 중지',
}

// 조치 상태
export const actionStatusLabel = {
  REQUESTED: '요청',
  IN_PROGRESS: '조치중',
  DONE: '조치완료',
  VERIFIED: '확인완료',
}
