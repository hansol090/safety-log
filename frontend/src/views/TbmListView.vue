<script setup>
import { ref, onMounted } from 'vue'
import { getTbmList } from '@/api/tbm'
import { todayString } from '@/utils/labels'

// 기간 (기본: 오늘 하루), 목록, 에러
const from = ref(todayString())
const to = ref(todayString())
const list = ref([])
const error = ref('')

// 기간으로 다시 불러오기 (31일 넘게 고르면 서버가 400 → 문구 그대로 보여 줌)
async function load() {
  error.value = ''
  try {
    list.value = await getTbmList(from.value, to.value)
  } catch (e) {
    error.value = e.message
  }
}

onMounted(load)
</script>

<template>
  <div class="head">
    <h2>TBM 일지</h2>
    <RouterLink to="/tbm/new" class="btn primary">오늘 TBM 작성</RouterLink>
  </div>
  <p class="muted">작업 전 위험 요인과 대책을 함께 확인한 기록이에요. 작업일은 서버가 오늘 날짜로 정해서 지난 날짜로 쓸 수 없어요.</p>

  <!-- 기간 고르기 (최대 31일) -->
  <div class="range">
    <input v-model="from" type="date" /> ~ <input v-model="to" type="date" />
    <button class="btn" @click="load">조회</button>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="!list.length" class="muted">이 기간 TBM 기록이 없어요.</p>

  <div class="list">
    <RouterLink v-for="t in list" :key="t.id" :to="`/tbm/${t.id}`" class="card item">
      <div class="row">
        <strong>{{ t.workContent }}</strong>
        <span class="muted small">{{ t.workDate }}</span>
      </div>
      <div class="muted">{{ t.siteName }}{{ t.zoneName ? ' · ' + t.zoneName : '' }} · {{ t.companyName }}</div>
      <div class="small">진행 {{ t.leaderName }} · 참석 {{ t.attendeeCount }}명</div>
    </RouterLink>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
h2 { margin: 0; }
.head .btn { text-decoration: none; }
.range { display: flex; gap: 6px; align-items: center; margin: 12px 0; flex-wrap: wrap; }
.range input { padding: 6px; border: 1px solid var(--line); border-radius: 10px; }
.list { display: grid; gap: 10px; }
.item { display: grid; gap: 4px; color: inherit; text-decoration: none; }
.item:hover { border-color: var(--primary); }
.row { display: flex; justify-content: space-between; gap: 8px; }
.small { font-size: 13px; }
</style>
