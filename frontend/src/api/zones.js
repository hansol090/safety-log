import { api } from './client'

// 사업장의 구역 목록
export function getZones(siteId) {
  return api(`/sites/${siteId}/zones`)
}

// 구역 점검 화면 정보 (원청만, 협력사는 403)
export function getZoneForm(zoneId, cycle) {
  return api(`/zones/${zoneId}/inspection-form?cycle=${cycle}`)
}

// 구역 점검 저장 (불량이어도 조치 요청은 만들지 않고 기록만)
export function saveZoneInspection(zoneId, templateId, answers, memo) {
  return api(`/zones/${zoneId}/inspections`, { method: 'POST', body: { templateId, answers, memo } })
}
