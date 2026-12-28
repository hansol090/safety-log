import { api } from './client'
import { auth } from '@/stores/auth'

// 로그인: 액세스 토큰은 응답 본문, 리프레시 토큰은 서버가 HttpOnly 쿠키로 심어 줌
export async function login(email, password, rememberMe) {
  const data = await api('/auth/login', { method: 'POST', body: { email, password, rememberMe } })
  auth.set(data)
  return data
}

// 로그아웃: 서버에서 리프레시 토큰 폐기 + 쿠키 삭제, 화면 상태도 지움
export async function logout() {
  try {
    await api('/auth/logout', { method: 'POST' })
  } finally {
    // 서버 요청이 실패해도 화면에서는 로그아웃
    auth.clear()
  }
}
