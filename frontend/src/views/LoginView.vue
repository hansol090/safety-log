<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '@/api/auth'

const route = useRoute()
const router = useRouter()
// 입력값
const email = ref('')
const password = ref('')
// 로그인 유지 (끄면 브라우저를 닫을 때 로그아웃)
const rememberMe = ref(true)
// 진행 중 표시와 에러 문구
const loading = ref(false)
const error = ref('')
// 샘플 계정 안내: 개발 서버(npm run dev)와 데모 서버(빌드할 때 VITE_DEMO=true)에서만 보여 줌
const isDev = import.meta.env.DEV || import.meta.env.VITE_DEMO === 'true'

// 로그인 → 원래 가려던 화면(없으면 대시보드)으로
async function onSubmit() {
  error.value = ''
  loading.value = true
  try {
    await login(email.value, password.value, rememberMe.value)
    router.push(route.query.redirect || '/')
  } catch (e) {
    // 서버가 보낸 문구 그대로 (예: 이메일 또는 비밀번호가 올바르지 않습니다.)
    error.value = e.message
  } finally {
    loading.value = false
  }
}

// 샘플 계정 채우기 (개발용)
function fill(sampleEmail) {
  email.value = sampleEmail
  password.value = 'dev1234!'
}
</script>

<template>
  <div class="wrap">
    <form class="card box" @submit.prevent="onSubmit">
      <div class="brand-big"><span class="logo">安</span><h1>안전일지</h1></div>
      <p class="muted">사업장 장비 점검·조치·TBM 기록</p>
      <label>이메일
        <input v-model.trim="email" type="email" autocomplete="username" required />
      </label>
      <label>비밀번호
        <input v-model="password" type="password" autocomplete="current-password" required />
      </label>
      <label class="check"><input v-model="rememberMe" type="checkbox" /> 로그인 유지 (14일)</label>
      <p v-if="error" class="error">{{ error }}</p>
      <button class="primary" :disabled="loading">{{ loading ? '로그인 중…' : '로그인' }}</button>

      <!-- 체험용 샘플 계정 (README와 같은 계정, 데이터는 가상) -->
      <div v-if="isDev" class="samples">
        <span class="muted">체험용 계정 (가상 데이터)</span>
        <button type="button" @click="fill('admin@safetylog.dev')">관리자</button>
        <button type="button" @click="fill('inspector@safetylog.dev')">점검자</button>
        <button type="button" @click="fill('partner@safetylog.dev')">협력사</button>
      </div>
    </form>
  </div>
</template>

<style scoped>
.wrap { min-height: 100vh; display: grid; place-items: center; padding: 16px; }
.box { width: 100%; max-width: 380px; display: grid; gap: 14px; padding: 28px; }
h1 { margin: 0; font-size: 24px; }
.brand-big { display: flex; align-items: center; gap: 10px; }
.brand-big .logo { width: 36px; height: 36px; border-radius: 10px; background: var(--primary); color: #fff; display: grid; place-items: center; font-weight: 800; }
label { display: grid; gap: 4px; font-size: 14px; }
input[type='email'], input[type='password'] { padding: 11px; border: 1px solid var(--line); border-radius: 10px; font-size: 16px; }
.check { display: flex; align-items: center; gap: 6px; }
.primary { padding: 12px; border: none; border-radius: 10px; background: var(--primary); color: #fff; font-size: 16px; }
.primary:disabled { opacity: .6; }
.samples { display: flex; gap: 6px; align-items: center; flex-wrap: wrap; font-size: 13px; }
.samples button { padding: 4px 10px; border: 1px solid var(--line); background: #fff; border-radius: 999px; }
</style>
