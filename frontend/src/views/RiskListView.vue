<script setup>
import { ref, onMounted } from 'vue'
import { getRiskList } from '@/api/risk'
import { auth } from '@/stores/auth'

// 위험성평가 목록
const list = ref([])
const error = ref('')

onMounted(async () => {
  try {
    list.value = await getRiskList()
  } catch (e) {
    error.value = e.message
  }
})
</script>

<template>
  <div class="head">
    <h2>위험성평가</h2>
    <!-- 작성은 원청만 (협력사는 보기만) -->
    <RouterLink v-if="auth.is('ADMIN', 'INSPECTOR')" to="/risks/new" class="btn primary">평가 작성</RouterLink>
  </div>
  <p class="muted">작업별 위험 요인을 빈도(1~5)×강도(1~4)로 평가해요. '보통' 이상은 감소 대책과 대책 후 점수가 필요해요.</p>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="!list.length" class="muted">평가가 없어요.</p>

  <div class="list">
    <RouterLink v-for="r in list" :key="r.id" :to="`/risks/${r.id}`" class="card item">
      <div class="row">
        <strong>{{ r.title }}</strong>
        <span class="muted small">{{ r.assessedOn }}</span>
      </div>
      <div class="muted">{{ r.siteName }}{{ r.zoneName ? ' · ' + r.zoneName : '' }} · {{ r.assessorName }}</div>
      <div class="chips">
        <span class="small">항목 {{ r.itemCount }}개</span>
        <span v-if="r.highCount" class="badge HIGH">높음 이상 {{ r.highCount }}</span>
        <span v-if="r.mediumCount" class="badge MEDIUM">보통 {{ r.mediumCount }}</span>
      </div>
    </RouterLink>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
h2 { margin: 0; }
.head .btn { text-decoration: none; }
.list { display: grid; gap: 10px; margin-top: 12px; }
.item { display: grid; gap: 6px; color: inherit; text-decoration: none; }
.item:hover { border-color: var(--primary); }
.row { display: flex; justify-content: space-between; gap: 8px; }
.chips { display: flex; gap: 6px; align-items: center; }
.small { font-size: 13px; }
</style>
