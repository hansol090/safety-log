import { api } from './client'

// 내 알림 (최근 50개 + 안 읽은 수)
export function getNotifications() {
  return api('/notifications')
}

// 알림 하나 읽음
export function readNotification(id) {
  return api(`/notifications/${id}/read`, { method: 'PATCH' })
}

// 내 알림 모두 읽음
export function readAllNotifications() {
  return api('/notifications/read-all', { method: 'PATCH' })
}

// 미점검 알림 지금 만들기 (관리자만, 이미 보낸 알림은 다시 안 만듦)
export function runMissedInspections() {
  return api('/notifications/missed-inspections/run', { method: 'POST' })
}
