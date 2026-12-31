import { api, apiBlob } from './client'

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

// 장비 종류 목록 (등록 화면의 선택지)
export function getEquipmentTypes() {
  return api('/equipment-types')
}

// 회사 목록 (관리자 직접 등록 때 반입 회사 선택지, 관리자만)
export function getCompanies() {
  return api('/companies')
}

// 관리자 직접 등록 (바로 반입 대기)
export function registerEquipment(body) {
  return api('/equipment', { method: 'POST', body })
}

// 협력사 등록 신청 (승인 대기)
export function applyEquipment(body) {
  return api('/equipment/requests', { method: 'POST', body })
}

// 반려된 신청을 고쳐서 재신청
export function resubmitEquipment(id, body) {
  return api(`/equipment/${id}/request`, { method: 'PUT', body })
}

// 원청 승인 (QR 발급)
export function approveEquipment(id) {
  return api(`/equipment/${id}/approve`, { method: 'POST', body: {} })
}

// 원청 반려 (사유 필수)
export function rejectEquipment(id, reason) {
  return api(`/equipment/${id}/reject`, { method: 'POST', body: { reason } })
}

// 승인 이력 (오래된 순)
export function getApprovals(id) {
  return api(`/equipment/${id}/approvals`)
}

// QR 이미지(PNG) 받기 (관리자, 승인된 장비만)
export function getQrImage(id) {
  return apiBlob(`/equipment/${id}/qr`)
}
