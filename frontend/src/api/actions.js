import { api } from './client'

// 조치 목록 (상태를 주면 그 상태만, 협력사는 서버가 자기 회사 담당만 돌려줌)
export function getActions(status) {
  return api(status ? `/actions?status=${status}` : '/actions')
}

// 조치 상세 (상태 변경 이력 포함)
export function getAction(id) {
  return api(`/actions/${id}`)
}

// 할당: 미할당 → 요청 (원청, 담당 회사·기한 필수, 지시사항 선택)
export function assignAction(id, companyId, dueDate, instruction) {
  return api(`/actions/${id}/assign`, { method: 'POST', body: { companyId, dueDate, instruction } })
}

// 착수: 요청 → 조치중 (담당 회사·관리자)
export function startAction(id) {
  return api(`/actions/${id}/start`, { method: 'POST' })
}

// 조치완료: 조치 내용(필수)과 사진(선택) (담당 회사·관리자)
export function completeAction(id, note, photoFileId) {
  return api(`/actions/${id}/complete`, { method: 'POST', body: { note, photoFileId } })
}

// 확인완료 (원청, 의견 선택)
export function verifyAction(id, comment) {
  return api(`/actions/${id}/verify`, { method: 'POST', body: { comment } })
}

// 반려: 조치완료 → 조치중 (원청, 사유 필수)
export function rejectAction(id, comment) {
  return api(`/actions/${id}/reject`, { method: 'POST', body: { comment } })
}
