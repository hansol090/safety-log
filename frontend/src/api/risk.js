import { api } from './client'

// 위험성평가 목록
export function getRiskList() {
  return api('/risk-assessments')
}

// 위험성평가 상세 (항목 포함)
export function getRisk(id) {
  return api(`/risk-assessments/${id}`)
}

// 위험성평가 작성 (원청만, 빈도·강도 범위와 대책 규칙은 서버가 한 번 더 검사)
export function createRisk(body) {
  return api('/risk-assessments', { method: 'POST', body })
}
