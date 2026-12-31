<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getActions } from '@/api/actions'
import { actionStatusLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 조치 목록과 상태 필터 (기본: 끝나지 않은 것만 보이게 '' 대신 화면에서 거름)
const list = ref([])
// 대시보드의 '미할당' 링크처럼 주소에 ?status=가 있으면 그 상태로 시작
const status = ref(useRoute().query.status ?? 'OPEN')
const error = ref('')
const loading = ref(false)

// 서버에는 상태 하나만 거를 수 있어서, '끝나지 않은 것'은 전체를 받아 화면에서 거름
async function load() {
  loading.value = true
  error.value = ''
  try {
    const all = await getActions(status.value === 'OPEN' || status.value === '' ? '' : status.value)
    list.value = status.value === 'OPEN' ? all.filter((a) => a.status !== 'VERIFIED') : all
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(status, load)
</script>

<template>
  <div class="head">
    <div>
      <h2>조치</h2>
      <p v-if="!auth.is('CONTRACTOR')" class="muted">점검 불량은 '미할당'으로 들어와요. 담당 회사·기한을 정해 할당해 주세요.</p>
      <p v-if="auth.is('CONTRACTOR')" class="muted">{{ auth.user.companyName }}에 할당된 조치만 보여요</p>
    </div>
    <select v-model="status">
      <option value="OPEN">끝나지 않은 조치</option>
      <option value="">전체</option>
      <option v-for="(label, key) in actionStatusLabel" :key="key" :value="key">{{ label }}</option>
    </select>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="loading" class="muted">불러오는 중…</p>
  <p v-else-if="!list.length" class="muted">조치가 없어요.</p>

  <!-- 미할당이 먼저, 그다음 기한이 가까운 순 (서버 정렬 그대로) -->
  <div class="list">
    <RouterLink v-for="a in list" :key="a.id" :to="`/actions/${a.id}`" class="card item">
      <div class="row">
        <strong>{{ a.manageNo ?? a.zoneName }} · {{ a.itemContent }}</strong>
        <span class="badge" :class="a.status">{{ actionStatusLabel[a.status] }}</span>
      </div>
      <div class="muted">{{ a.failNote }}</div>
      <div v-if="a.status === 'UNASSIGNED'" class="row small">
        <span class="muted">{{ a.siteName }}{{ a.zoneName ? ' · 구역' : '' }}</span>
        <span class="error">할당 필요</span>
      </div>
      <div v-else class="row small">
        <span class="muted">담당 {{ a.assigneeCompanyName }}</span>
        <span :class="a.overdue ? 'badge overdue' : 'muted'">기한 {{ a.dueDate }}{{ a.overdue ? ' 지남' : '' }}</span>
      </div>
    </RouterLink>
  </div>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 12px; gap: 12px; }
h2 { margin: 0; }
.head p { margin: 4px 0 0; }
select { padding: 6px 10px; border: 1px solid var(--line); border-radius: 10px; background: #fff; }
.list { display: grid; gap: 10px; }
.item { display: grid; gap: 6px; color: inherit; text-decoration: none; }
.item:hover { border-color: var(--primary); }
.row { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.small { font-size: 13px; }
</style>
