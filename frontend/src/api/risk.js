import { api } from './client'

// 위험성평가 목록 (상태를 주면 그 상태만, 협력사는 서버가 승인된 것 + 자기 회사 것만 돌려줌)
export function getRiskList(status) {
  return api(status ? `/risk-assessments?status=${status}` : '/risk-assessments')
}

// 위험성평가 상세 (항목 포함)
export function getRisk(id) {
  return api(`/risk-assessments/${id}`)
}

// 위험성평가 작성 (원청은 바로 승인, 협력사는 승인 대기, 빈도·강도 범위와 대책 규칙은 서버가 한 번 더 검사)
export function createRisk(body) {
  return api('/risk-assessments', { method: 'POST', body })
}

// 고쳐서 다시 제출 (작성 회사만, 승인 대기·반려 상태에서)
export function resubmitRisk(id, body) {
  return api(`/risk-assessments/${id}`, { method: 'PUT', body })
}

// 원청 승인
export function approveRisk(id) {
  return api(`/risk-assessments/${id}/approve`, { method: 'POST', body: {} })
}

// 원청 반려 (의견 필수)
export function rejectRisk(id, comment) {
  return api(`/risk-assessments/${id}/reject`, { method: 'POST', body: { comment } })
}
