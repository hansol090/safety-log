<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getRiskList } from '@/api/risk'
import { riskStatusLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 위험성평가 목록, 상태 필터('' = 전체, 대시보드 링크는 ?status=SUBMITTED로 들어옴)
const list = ref([])
const status = ref(useRoute().query.status ?? '')
const error = ref('')

// 목록 불러오기
async function load() {
  error.value = ''
  try {
    list.value = await getRiskList(status.value)
  } catch (e) {
    error.value = e.message
  }
}
onMounted(load)
watch(status, load)
</script>

<template>
  <div class="head">
    <h2>위험성평가</h2>
    <div class="tools">
      <select v-model="status">
        <option value="">전체 상태</option>
        <option v-for="(label, key) in riskStatusLabel" :key="key" :value="key">{{ label }}</option>
      </select>
      <!-- 누구나 작성 (협력사가 쓰면 원청 승인을 거쳐 공유) -->
      <RouterLink to="/risks/new" class="btn primary">평가 작성</RouterLink>
    </div>
  </div>
  <p class="muted">작업별 위험 요인을 빈도(1~5)×강도(1~4)로 평가해요. '보통' 이상은 감소 대책과 대책 후 점수가 필요해요.
    <template v-if="auth.is('CONTRACTOR')"> 협력사가 쓴 평가는 원청이 승인하면 다른 회사와 공유돼요.</template></p>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="!list.length" class="muted">평가가 없어요.</p>

  <div class="list">
    <RouterLink v-for="r in list" :key="r.id" :to="`/risks/${r.id}`" class="card item">
      <div class="row">
        <strong>{{ r.title }}</strong>
        <span class="badge" :class="r.status">{{ riskStatusLabel[r.status] }}</span>
      </div>
      <div class="muted">{{ r.assessedOn }} · {{ r.siteName }}{{ r.zoneName ? ' · ' + r.zoneName : '' }} · {{ r.companyName }} {{ r.assessorName }}</div>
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
.tools { display: flex; gap: 8px; align-items: center; }
select { padding: 6px 10px; border: 1px solid var(--line); border-radius: 10px; background: #fff; }
.head .btn { text-decoration: none; }
.list { display: grid; gap: 10px; margin-top: 12px; }
.item { display: grid; gap: 6px; color: inherit; text-decoration: none; }
.item:hover { border-color: var(--primary); }
.row { display: flex; justify-content: space-between; gap: 8px; }
.chips { display: flex; gap: 6px; align-items: center; }
.small { font-size: 13px; }
</style>
