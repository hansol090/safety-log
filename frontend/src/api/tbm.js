import { api } from './client'

// TBM 목록 (기간을 안 주면 오늘, 최대 31일, 협력사는 자기 회사 것만)
export function getTbmList(from, to) {
  const q = new URLSearchParams()
  if (from) q.set('from', from)
  if (to) q.set('to', to)
  return api(`/tbm${q.size ? `?${q}` : ''}`)
}

// TBM 상세 (참석자 명단 포함)
export function getTbm(id) {
  return api(`/tbm/${id}`)
}

// TBM 작성 (작업일은 서버가 오늘로 정함)
export function createTbm(body) {
  return api('/tbm', { method: 'POST', body })
}

// 늦게 온 참석자 추가 (작성자 본인만, 작업 당일만)
export function addTbmAttendees(id, attendees) {
  return api(`/tbm/${id}/attendees`, { method: 'POST', body: { attendees } })
}
