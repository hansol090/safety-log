<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getEquipmentList } from '@/api/equipment'
import { equipmentStatusLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 장비 목록, 상태 필터('' = 전체), 에러
const list = ref([])
// 대시보드의 '승인 대기' 링크처럼 주소에 ?status=가 있으면 그 상태로 시작
const status = ref(useRoute().query.status ?? '')
const error = ref('')
const loading = ref(false)

// 목록 불러오기
async function load() {
  loading.value = true
  error.value = ''
  try {
    list.value = await getEquipmentList(status.value)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

// 정기검사 만료가 30일 안이면 경고 (오늘 날짜와 비교)
function dueSoon(date) {
  if (!date) return false
  const days = (new Date(date) - new Date()) / 86400000
  return days <= 30
}

onMounted(load)
watch(status, load)
</script>

<template>
  <div class="head">
    <h2>장비</h2>
    <div class="tools">
      <select v-model="status">
        <option value="">전체 상태</option>
        <option v-for="(label, key) in equipmentStatusLabel" :key="key" :value="key">{{ label }}</option>
      </select>
      <!-- 협력사는 등록 신청, 관리자는 직접 등록 (점검자는 승인만) -->
      <RouterLink v-if="auth.is('CONTRACTOR', 'ADMIN')" to="/equipment/new" class="btn primary">
        {{ auth.is('ADMIN') ? '장비 등록' : '등록 신청' }}
      </RouterLink>
    </div>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="loading" class="muted">불러오는 중…</p>
  <p v-else-if="!list.length" class="muted">장비가 없어요.</p>

  <!-- 카드 한 장 = 장비 한 대, 누르면 상세로 -->
  <div class="list">
    <RouterLink v-for="e in list" :key="e.id" :to="`/equipment/${e.id}`" class="card item">
      <div class="row">
        <strong>{{ e.manageNo }}</strong>
        <span class="badge" :class="e.status">{{ equipmentStatusLabel[e.status] }}</span>
      </div>
      <div class="muted">{{ e.typeName }} · {{ e.model || '모델 미등록' }}</div>
      <div class="muted">{{ e.ownerCompanyName }} · {{ e.siteName }}</div>
      <div v-if="e.legalInspectionDue" :class="{ error: dueSoon(e.legalInspectionDue) }" class="small">
        정기검사 만료 {{ e.legalInspectionDue }}
      </div>
    </RouterLink>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
h2 { margin: 0; }
.tools { display: flex; gap: 8px; align-items: center; }
select { padding: 6px 10px; border: 1px solid var(--line); border-radius: 10px; background: #fff; }
.list { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 12px; }
.item { display: grid; gap: 4px; color: inherit; text-decoration: none; }
.item:hover { border-color: var(--primary); }
.row { display: flex; justify-content: space-between; align-items: center; }
.small { font-size: 13px; }
</style>
