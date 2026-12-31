<script setup>
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth } from '@/stores/auth'
import { notice } from '@/stores/notice'
import { logout } from '@/api/auth'
import { roleLabel } from '@/utils/labels'
import LogoMark from '@/components/LogoMark.vue'

const route = useRoute()
const router = useRouter()
// 휴대폰에서 사이드 메뉴 열림 여부
const menuOpen = ref(false)

// 사이드 메뉴 (roles가 있으면 그 역할만 보임, icon은 아래 ICONS의 이름)
const MENUS = [
  { to: '/', label: '대시보드', icon: 'home' },
  { to: '/equipment', label: '장비 점검', icon: 'truck' },
  { to: '/zones', label: '구역 점검', icon: 'map', roles: ['ADMIN', 'INSPECTOR'] },
  { to: '/actions', label: '조치', icon: 'wrench' },
  { to: '/tbm', label: 'TBM 일지', icon: 'users' },
  { to: '/risks', label: '위험성평가', icon: 'shield' },
  { to: '/notifications', label: '알림', icon: 'bell' },
]
const menus = computed(() => MENUS.filter((m) => !m.roles || auth.is(...m.roles)))

// 지금 화면이 이 메뉴 아래인지 (대시보드는 정확히 '/'일 때만)
function isOn(to) {
  return to === '/' ? route.path === '/' : route.path.startsWith(to)
}

// 선 아이콘 (SVG 경로만, 라이브러리 없이)
const ICONS = {
  home: 'M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z',
  truck: 'M3 6h11v10H3zM14 9h4l3 3v4h-7M7 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4zm10 0a2 2 0 1 0 0-4 2 2 0 0 0 0 4z',
  map: 'M9 4 3 6v14l6-2 6 2 6-2V4l-6 2-6-2zm0 0v14m6-12v14',
  wrench: 'M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4z',
  users: 'M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm-7 10a7 7 0 0 1 14 0M17 3.5a4 4 0 0 1 0 7M22 21a6 6 0 0 0-4-5.7',
  shield: 'M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6z',
  bell: 'M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8M10 20a2 2 0 0 0 4 0',
}

// 시간대별 인사 (참고 디자인의 "Good Morning" 자리)
const greeting = computed(() => {
  const h = new Date().getHours()
  return h < 12 ? '좋은 아침이에요' : h < 18 ? '오늘도 안전한 하루 보내세요' : '오늘 하루 수고 많으셨어요'
})
// 오늘 날짜 (예: 12월 30일 수요일)
const today = new Date().toLocaleDateString('ko-KR', { month: 'long', day: 'numeric', weekday: 'long' })

// 로그인한 사람이 바뀔 때마다 안 읽은 알림 수 다시 세기
watch(
  () => auth.user,
  (user) => (user ? notice.refresh() : (notice.unread = 0)),
  { immediate: true },
)
// 화면을 옮기면 휴대폰 메뉴 닫기
watch(() => route.path, () => (menuOpen.value = false))

// 로그아웃 후 로그인 화면으로
async function onLogout() {
  await logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <!-- 로그인 화면은 메뉴 없이 -->
  <RouterView v-if="!auth.user" />

  <div v-else class="shell">
    <!-- 왼쪽 사이드 메뉴 -->
    <aside class="side" :class="{ open: menuOpen }">
      <RouterLink to="/" class="brand"><LogoMark :size="28" />안전일지</RouterLink>
      <RouterLink v-for="m in menus" :key="m.to" :to="m.to" class="menu" :class="{ on: isOn(m.to) }">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">
          <path :d="ICONS[m.icon]" />
        </svg>
        {{ m.label }}
      </RouterLink>
      <div class="bottom">{{ auth.user.companyName }}</div>
    </aside>

    <div class="main">
      <!-- 윗줄: 인사말 / 알림 종 / 사용자 -->
      <header class="topbar">
        <div style="display: flex; gap: 10px; align-items: center">
          <button class="menu-btn" @click="menuOpen = !menuOpen">메뉴</button>
          <div class="hello">
            <strong>{{ greeting }}, {{ auth.user.name }}님</strong>
            <div>{{ today }}</div>
          </div>
        </div>
        <div class="me">
          <RouterLink to="/notifications" class="bell" title="알림">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path :d="ICONS.bell" /></svg>
            <span v-if="notice.unread" class="dot">{{ notice.unread }}</span>
          </RouterLink>
          <div class="user">
            <span class="avatar">{{ auth.user.name.slice(0, 1) }}</span>
            <div class="who">{{ auth.user.name }}<br /><small>{{ roleLabel[auth.user.role] }}</small></div>
            <button class="link" @click="onLogout">로그아웃</button>
          </div>
        </div>
      </header>

      <!-- 안내 띠: 안 읽은 알림이 있을 때 (참고 디자인의 맨 위 노란 띠) -->
      <div v-if="notice.unread && route.path !== '/notifications'" class="notice-bar">
        <span>읽지 않은 알림이 {{ notice.unread }}건 있어요. 오늘 점검하지 않은 장비·구역을 확인해 주세요.</span>
        <RouterLink to="/notifications">알림 보기</RouterLink>
      </div>

      <main class="page">
        <RouterView />
      </main>
    </div>
  </div>
</template>
