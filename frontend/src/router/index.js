import { createRouter, createWebHistory } from 'vue-router'
import { auth } from '@/stores/auth'
import LoginView from '@/views/LoginView.vue'
import DashboardView from '@/views/DashboardView.vue'
import EquipmentListView from '@/views/EquipmentListView.vue'
import EquipmentDetailView from '@/views/EquipmentDetailView.vue'
import EquipmentFormView from '@/views/EquipmentFormView.vue'
import InspectionView from '@/views/InspectionView.vue'
import ActionListView from '@/views/ActionListView.vue'
import ActionDetailView from '@/views/ActionDetailView.vue'
import ZoneListView from '@/views/ZoneListView.vue'
import NotificationView from '@/views/NotificationView.vue'
import TbmListView from '@/views/TbmListView.vue'
import TbmFormView from '@/views/TbmFormView.vue'
import TbmDetailView from '@/views/TbmDetailView.vue'
import RiskListView from '@/views/RiskListView.vue'
import RiskFormView from '@/views/RiskFormView.vue'
import RiskDetailView from '@/views/RiskDetailView.vue'

// 화면 주소 목록 (meta.public: 로그인 없이 볼 수 있는 화면)
const routes = [
  { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
  { path: '/', name: 'dashboard', component: DashboardView },
  // 장비 목록 → 장비 상세(주기별 점검 상태·이력) → 점검 화면
  { path: '/equipment', name: 'equipment', component: EquipmentListView },
  // 등록: 관리자는 직접 등록, 협력사는 신청 / 반려된 신청 고치기는 협력사만 ('/equipment/new'를 ':id'보다 먼저)
  { path: '/equipment/new', name: 'equipment-new', component: EquipmentFormView, meta: { roles: ['ADMIN', 'CONTRACTOR'] } },
  { path: '/equipment/:id/edit', name: 'equipment-edit', component: EquipmentFormView, props: true,
    meta: { roles: ['CONTRACTOR'] } },
  { path: '/equipment/:id', name: 'equipment-detail', component: EquipmentDetailView, props: true },
  // 점검 화면 하나를 장비·구역이 같이 씀 (kind로 구분)
  { path: '/equipment/:id/inspect/:cycle', name: 'inspect', component: InspectionView,
    props: (route) => ({ ...route.params, kind: 'equipment' }) },
  // 조치 목록 → 조치 상세(착수·조치완료·확인·반려)
  { path: '/actions', name: 'actions', component: ActionListView },
  { path: '/actions/:id', name: 'action-detail', component: ActionDetailView, props: true },
  // 구역 목록·구역 점검 (meta.roles: 이 역할만 들어올 수 있음)
  { path: '/zones', name: 'zones', component: ZoneListView, meta: { roles: ['ADMIN', 'INSPECTOR'] } },
  { path: '/zones/:id/inspect/:cycle', name: 'zone-inspect', component: InspectionView,
    props: (route) => ({ ...route.params, kind: 'zone' }), meta: { roles: ['ADMIN', 'INSPECTOR'] } },
  { path: '/notifications', name: 'notifications', component: NotificationView },
  // TBM: 목록 → 작성 / 상세(늦게 온 참석자 추가)  ('/tbm/new'를 '/tbm/:id'보다 먼저)
  { path: '/tbm', name: 'tbm', component: TbmListView },
  { path: '/tbm/new', name: 'tbm-new', component: TbmFormView },
  { path: '/tbm/:id', name: 'tbm-detail', component: TbmDetailView, props: true },
  // 위험성평가: 목록·상세·작성은 모두 (협력사 평가는 원청 승인 필요), 고치기는 작성 회사 (서버가 검사)
  { path: '/risks', name: 'risks', component: RiskListView },
  { path: '/risks/new', name: 'risk-new', component: RiskFormView },
  { path: '/risks/:id/edit', name: 'risk-edit', component: RiskFormView, props: true },
  { path: '/risks/:id', name: 'risk-detail', component: RiskDetailView, props: true },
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
  // 역할이 정해진 화면인데 내 역할이 아니면 대시보드로 (서버도 403으로 막음)
  if (to.meta.roles && !auth.is(...to.meta.roles)) {
    return { name: 'dashboard' }
  }
  // 이미 로그인했는데 로그인 화면으로 가면 대시보드로
  if (to.name === 'login' && auth.user) {
    return { name: 'dashboard' }
  }
})

export default router
