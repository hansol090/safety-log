import { api } from './client'

// 대시보드 (사업장을 안 주면 전체)
export function getDashboard(siteId) {
  return api(siteId ? `/dashboard?siteId=${siteId}` : '/dashboard')
}

// 사업장 목록
export function getSites() {
  return api('/sites')
}

// 내 알림 (최근 50개 + 안 읽은 수)
export function getNotifications() {
  return api('/notifications')
}
