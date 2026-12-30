<script setup>
import { ref, onMounted } from 'vue'
import { getNotifications, readNotification, readAllNotifications, runMissedInspections } from '@/api/notifications'
import { notice } from '@/stores/notice'
import { auth } from '@/stores/auth'

// 알림 목록과 안내 문구
const items = ref([])
const message = ref('')
const error = ref('')

// 목록 불러오기 (머리글 숫자도 같이 맞춤)
async function load() {
  try {
    const data = await getNotifications()
    items.value = data.items
    notice.unread = data.unreadCount
  } catch (e) {
    error.value = e.message
  }
}

// 하나 읽음 (이미 읽은 건 서버에 다시 보내지 않음)
async function onRead(n) {
  if (n.read) return
  await readNotification(n.id)
  n.read = true
  notice.unread = Math.max(0, notice.unread - 1)
}

// 모두 읽음
async function onReadAll() {
  const { updated } = await readAllNotifications()
  message.value = `${updated}건을 읽음으로 바꿨어요.`
  await load()
}

// 미점검 알림 지금 만들기 (관리자, 평소에는 매일 16시에 자동)
async function onRun() {
  const { created } = await runMissedInspections()
  message.value = created ? `알림 ${created}건을 만들었어요.` : '새로 만들 알림이 없어요 (이미 보냈거나 미점검이 없음).'
  await load()
}

// 날짜·시각 보기 좋게
function time(t) {
  return t.replace('T', ' ').slice(0, 16)
}

onMounted(load)
</script>

<template>
  <div class="head">
    <h2>알림</h2>
    <div class="tools">
      <button v-if="auth.is('ADMIN')" class="btn" @click="onRun">미점검 알림 지금 만들기</button>
      <button class="btn" :disabled="!notice.unread" @click="onReadAll">모두 읽음</button>
    </div>
  </div>
  <p class="muted">매일 16시에 오늘 일일 점검을 안 한 장비·구역을 알려 드려요. 협력사는 자기 회사 장비만 받아요.</p>
  <p v-if="message">{{ message }}</p>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="!items.length" class="muted">알림이 없어요.</p>

  <!-- 안 읽은 알림은 왼쪽 띠와 굵은 제목, 누르면 읽음 -->
  <div class="list">
    <div v-for="n in items" :key="n.id" class="card item" :class="{ unread: !n.read }" @click="onRead(n)">
      <div class="row">
        <strong>{{ n.title }}</strong>
        <span class="muted small">{{ time(n.createdAt) }}</span>
      </div>
      <!-- 줄바꿈(장비 줄, 구역 줄)을 그대로 보여 줌 -->
      <div class="msg">{{ n.message }}</div>
    </div>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
h2 { margin: 0; }
.tools { display: flex; gap: 8px; }
.list { display: grid; gap: 10px; margin-top: 12px; }
.item { display: grid; gap: 6px; cursor: pointer; }
.item.unread { border-left: 4px solid var(--warn); }
.item:not(.unread) strong { font-weight: 500; color: var(--muted); }
.row { display: flex; justify-content: space-between; gap: 8px; }
.msg { white-space: pre-line; font-size: 14px; }
.small { font-size: 13px; }
</style>
