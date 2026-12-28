import { api } from './client'

// 장비 목록 (상태를 주면 그 상태만, 협력사는 서버가 자기 회사 장비만 돌려줌)
export function getEquipmentList(status) {
  return api(status ? `/equipment?status=${status}` : '/equipment')
}

// 장비 상세
export function getEquipment(id) {
  return api(`/equipment/${id}`)
}

// 장비 점검 이력 (최신순)
export function getInspectionHistory(id) {
  return api(`/equipment/${id}/inspections`)
}

// 점검 화면 정보 (점검표·이번 기간 점검 여부·지금 점검 가능한지)
export function getInspectionForm(id, cycle) {
  return api(`/equipment/${id}/inspection-form?cycle=${cycle}`)
}

// 점검 결과 저장 (answers: [{ seq, ok, note }])
export function saveInspection(id, templateId, answers, memo) {
  return api(`/equipment/${id}/inspections`, { method: 'POST', body: { templateId, answers, memo } })
}
