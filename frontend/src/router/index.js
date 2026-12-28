import { createRouter, createWebHistory } from 'vue-router'
import { auth } from '@/stores/auth'
import LoginView from '@/views/LoginView.vue'
import DashboardView from '@/views/DashboardView.vue'

// 화면 주소 목록 (meta.public: 로그인 없이 볼 수 있는 화면)
const routes = [
  { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
  { path: '/', name: 'dashboard', component: DashboardView },
]

const router = createRouter({
  // 주소에 #이 붙지 않는 방식 (/login, /)
  history: createWebHistory(),
  routes,
})

// 화면을 바꾸기 전에 로그인 확인
router.beforeEach(async (to) => {
  // 처음 열었을 때 한 번: 리프레시 쿠키가 있으면 로그인 복구 (새로고침해도 로그인 유지)
  await auth.init()
  // 로그인이 필요한 화면인데 로그인 안 했으면 로그인 화면으로 (다녀올 주소를 기억)
  if (!to.meta.public && !auth.user) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  // 이미 로그인했는데 로그인 화면으로 가면 대시보드로
  if (to.name === 'login' && auth.user) {
    return { name: 'dashboard' }
  }
})

export default router
