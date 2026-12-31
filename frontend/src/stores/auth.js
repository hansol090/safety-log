import { reactive } from 'vue'

// 로그인 상태 (여러 화면이 같이 쓰는 값이라 reactive 하나로 공유)
// 액세스 토큰은 localStorage에 저장하지 않고 메모리에만 둠
// → 새로고침하면 사라지지만, HttpOnly 쿠키에 있는 리프레시 토큰으로 다시 받아옴 (자바스크립트가 토큰을 오래 들고 있지 않음)
export const auth = reactive({
  // 액세스 토큰 (30분)
  token: null,
  // 로그인한 사용자 { userId, name, email, role, companyId, companyName }
  user: null,
  // 앱을 처음 열 때 로그인 복구를 시도했는지 (라우터가 기다리는 데 사용)
  ready: false,

  // 로그인 응답(LoginResponse)을 상태에 저장
  set(data) {
    this.token = data.token
    this.user = {
      userId: data.userId,
      name: data.name,
      email: data.email,
      role: data.role,
      companyId: data.companyId,
      companyName: data.companyName,
    }
  },

  // 로그인 상태 지우기
  clear() {
    this.token = null
    this.user = null
  },

  // 리프레시 토큰 쿠키로 새 액세스 토큰 받기 (성공 true / 실패 false)
  async refresh() {
    const response = await fetch('/api/auth/refresh', { method: 'POST' })
    if (!response.ok) return false
    this.set(await response.json())
    return true
  },

  // 앱 시작 시 한 번: 쿠키가 남아 있으면 로그인 상태 복구
  async init() {
    if (!this.ready) {
      await this.refresh()
      this.ready = true
    }
  },

  // 역할 확인 (메뉴·버튼 보여 줄지 정할 때)
  is(...roles) {
    return this.user != null && roles.includes(this.user.role)
  },
})
