import { auth } from '@/stores/auth'

// 모든 API 호출이 지나가는 한 곳 (LexiVault 때 주소·토큰·에러 처리가 파일마다 흩어졌던 걸 정리)
// ① 주소 앞부분 '/api' (Vite가 백엔드로 넘김)
// ② 액세스 토큰을 Authorization 헤더에 붙임
// ③ 401이면 리프레시 토큰으로 한 번 재발급 받고 다시 시도, 그래도 안 되면 로그아웃
// ④ 에러 응답의 message를 꺼내 화면에 보여 줄 수 있게 함

// 서버가 보낸 에러 (status: HTTP 상태, code: 에러 코드)
export class ApiError extends Error {
  constructor(status, code, message) {
    super(message)
    this.status = status
    this.code = code
  }
}

// API 호출 (path는 '/dashboard'처럼 /api 뒤 부분)
export async function api(path, { method = 'GET', body, retry = true } = {}) {
  const headers = {}
  // 파일 업로드(FormData)는 브라우저가 경계값까지 넣어 형식을 정하므로 그대로 보냄
  const isForm = body instanceof FormData
  // 그 밖에 보낼 본문이 있으면 JSON으로
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json'
  // 로그인 상태면 토큰 붙이기
  if (auth.token) headers['Authorization'] = `Bearer ${auth.token}`

  const response = await fetch(`/api${path}`, {
    method,
    headers,
    body: body === undefined || isForm ? body : JSON.stringify(body),
  })

  // 토큰 만료(401) → 재발급 성공하면 한 번만 다시 시도 (무한 반복 방지: retry=false)
  if (response.status === 401 && retry && auth.token) {
    const refreshed = await auth.refresh()
    if (refreshed) return api(path, { method, body, retry: false })
    auth.clear()
    throw new ApiError(401, 'TOKEN_EXPIRED', '로그인이 만료되었습니다. 다시 로그인해 주세요.')
  }

  // 내용이 없는 응답 (204)
  if (response.status === 204) return null

  // 서버 응답은 항상 JSON (성공·에러 모두)
  const data = await response.json().catch(() => null)
  if (!response.ok) {
    throw new ApiError(response.status, data?.code, data?.message ?? `요청 실패 (HTTP ${response.status})`)
  }
  return data
}

// 이미지 같은 파일 받기 (JSON이 아닌 응답용, 토큰 만료 시 한 번 재발급 후 다시 시도)
export async function apiBlob(path, retry = true) {
  const headers = auth.token ? { Authorization: `Bearer ${auth.token}` } : {}
  const response = await fetch(`/api${path}`, { headers })
  if (response.status === 401 && retry && auth.token) {
    if (await auth.refresh()) return apiBlob(path, false)
    auth.clear()
    throw new ApiError(401, 'TOKEN_EXPIRED', '로그인이 만료되었습니다. 다시 로그인해 주세요.')
  }
  // 에러는 JSON으로 오므로 메시지를 꺼내서 던짐
  if (!response.ok) {
    const data = await response.json().catch(() => null)
    throw new ApiError(response.status, data?.code, data?.message ?? `요청 실패 (HTTP ${response.status})`)
  }
  return response.blob()
}
