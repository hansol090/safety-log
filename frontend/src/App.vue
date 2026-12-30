<script setup>
import { watch } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '@/stores/auth'
import { notice } from '@/stores/notice'
import { logout } from '@/api/auth'
import { roleLabel } from '@/utils/labels'

const router = useRouter()

// 로그인한 사람이 바뀔 때마다 안 읽은 알림 수 다시 세기
watch(
  () => auth.user,
  (user) => (user ? notice.refresh() : (notice.unread = 0)),
  { immediate: true },
)

// 로그아웃 후 로그인 화면으로
async function onLogout() {
  await logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <!-- 로그인했을 때만 위쪽 머리글 -->
  <header v-if="auth.user" class="topbar">
    <div class="nav">
      <strong class="brand">안전일지</strong>
      <!-- 메뉴 (지금 화면은 굵게) -->
      <RouterLink to="/">대시보드</RouterLink>
      <RouterLink to="/equipment">장비</RouterLink>
      <RouterLink to="/actions">조치</RouterLink>
      <!-- 구역 점검은 원청만 -->
      <RouterLink v-if="auth.is('ADMIN', 'INSPECTOR')" to="/zones">구역</RouterLink>
      <RouterLink to="/tbm">TBM</RouterLink>
      <RouterLink to="/risks">위험성평가</RouterLink>
    </div>
    <div class="me">
      <!-- 안 읽은 알림이 있으면 숫자 표시 -->
      <RouterLink to="/notifications" class="bell" :class="{ on: notice.unread > 0 }">알림 {{ notice.unread }}</RouterLink>
      <span>{{ auth.user.name }} · {{ roleLabel[auth.user.role] }} · {{ auth.user.companyName }}</span>
      <button class="link" @click="onLogout">로그아웃</button>
    </div>
  </header>
  <!-- 주소에 맞는 화면이 그려지는 자리 -->
  <main class="page">
    <RouterView />
  </main>
</template>
