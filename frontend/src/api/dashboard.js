import { api } from './client'

// 대시보드 (사업장을 안 주면 전체)
export function getDashboard(siteId) {
  return api(siteId ? `/dashboard?siteId=${siteId}` : '/dashboard')
}

// 사업장 목록
export function getSites() {
  return api('/sites')
}
