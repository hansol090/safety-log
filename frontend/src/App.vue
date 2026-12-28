<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '@/stores/auth'
import { logout } from '@/api/auth'
import { getNotifications } from '@/api/dashboard'
import { roleLabel } from '@/utils/labels'

const router = useRouter()
// 안 읽은 알림 수 (머리글의 숫자)
const unread = ref(0)

// 로그인한 사람이 바뀔 때마다 알림 수 다시 읽기
watch(
  () => auth.user,
  async (user) => {
    unread.value = 0
    if (user) {
      try {
        unread.value = (await getNotifications()).unreadCount
      } catch {
        // 알림 수를 못 읽어도 화면은 그대로 사용
      }
    }
  },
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
    </div>
    <div class="me">
      <!-- 안 읽은 알림이 있으면 숫자 표시 -->
      <span class="bell" :class="{ on: unread > 0 }">알림 {{ unread }}</span>
      <span>{{ auth.user.name }} · {{ roleLabel[auth.user.role] }} · {{ auth.user.companyName }}</span>
      <button class="link" @click="onLogout">로그아웃</button>
    </div>
  </header>
  <!-- 주소에 맞는 화면이 그려지는 자리 -->
  <main class="page">
    <RouterView />
  </main>
</template>
