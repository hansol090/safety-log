<script setup>
import { ref, onMounted, watch } from 'vue'
import { getDashboard, getSites } from '@/api/dashboard'
import { auth } from '@/stores/auth'
import { cycleLabel, equipmentStatusLabel, actionStatusLabel } from '@/utils/labels'

// 서버에서 받은 대시보드 (DashboardResponse 모양 그대로)
const data = ref(null)
// 사업장 목록과 고른 사업장 ('' = 전체)
const sites = ref([])
const siteId = ref('')
// 불러오는 중, 에러 문구
const loading = ref(false)
const error = ref('')

// 대시보드 다시 불러오기
async function load() {
  loading.value = true
  error.value = ''
  try {
    data.value = await getDashboard(siteId.value)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

// 진행률 퍼센트 (대상이 0이면 100%로 보여 줌: 할 점검이 없음)
function percent(c) {
  return c.targetCount === 0 ? 100 : Math.round((c.doneCount / c.targetCount) * 100)
}

// 처음 열 때 사업장 목록과 대시보드를 같이 불러옴
onMounted(async () => {
  try {
    sites.value = await getSites()
  } catch {
    // 사업장 목록이 없어도 전체 대시보드는 볼 수 있음
  }
  await load()
})
// 사업장을 바꾸면 다시 불러옴
watch(siteId, load)
</script>

<template>
  <div class="head">
    <div>
      <h2>오늘 챙길 일</h2>
      <!-- 협력사는 자기 회사 숫자만 보인다는 안내 -->
      <p class="muted">
        {{ data?.date }} 기준
        <span v-if="auth.is('CONTRACTOR')"> · {{ auth.user.companyName }} 장비·조치만 보여요</span>
      </p>
    </div>
    <div class="tools">
      <select v-model="siteId">
        <option value="">전체 사업장</option>
        <option v-for="s in sites" :key="s.id" :value="s.id">{{ s.name }}</option>
      </select>
      <button @click="load" :disabled="loading">새로고침</button>
    </div>
  </div>

  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="!data" class="muted">불러오는 중…</p>

  <template v-else>
    <!-- 1) 주기별 점검 진행률 -->
    <section class="grid3">
      <div v-for="c in data.inspections" :key="c.cycle" class="card">
        <div class="row">
          <strong>{{ cycleLabel[c.cycle] }} 점검</strong>
          <span class="muted">{{ c.periodKey }}</span>
        </div>
        <div class="big">{{ c.doneCount }} / {{ c.targetCount }}대</div>
        <!-- 진행 막대: 100%면 초록, 아니면 노랑 -->
        <div class="bar"><div :class="{ full: percent(c) === 100 }" :style="{ width: percent(c) + '%' }"></div></div>
        <ul v-if="c.missing.length" class="missing">
          <li v-for="m in c.missing" :key="m.equipmentId">
            <!-- 누르면 바로 그 장비의 점검 화면 -->
            <RouterLink :to="`/equipment/${m.equipmentId}/inspect/${c.cycle}`">{{ m.manageNo }}</RouterLink>
            <span class="muted">{{ m.typeName }} · {{ m.ownerCompanyName }}</span>
          </li>
        </ul>
        <p v-else class="muted">남은 점검 없음</p>
      </div>
    </section>

    <!-- 2) 장비 상태와 끝나지 않은 조치 -->
    <section class="grid2">
      <div class="card">
        <strong>장비 상태</strong>
        <div class="chips">
          <span v-for="(count, status) in data.equipmentStatus" :key="status" class="chip" :class="status">
            {{ equipmentStatusLabel[status] }} {{ count }}
          </span>
        </div>
      </div>
      <div class="card">
        <strong>끝나지 않은 조치</strong>
        <div class="chips">
          <span v-for="(count, status) in data.openActions" :key="status" class="chip">
            {{ actionStatusLabel[status] }} {{ count }}
          </span>
        </div>
      </div>
    </section>

    <!-- 3) 기한 지난 조치 -->
    <section class="card">
      <strong>기한 지난 조치</strong>
      <table v-if="data.overdueActions.length">
        <thead><tr><th>장비</th><th>불량 항목</th><th>담당</th><th>상태</th><th>기한</th></tr></thead>
        <tbody>
          <tr v-for="a in data.overdueActions" :key="a.id">
            <td><RouterLink :to="`/equipment/${a.equipmentId}`">{{ a.manageNo }}</RouterLink></td>
            <td><RouterLink :to="`/actions/${a.id}`">{{ a.itemContent }}</RouterLink></td>
            <td>{{ a.assigneeCompanyName }}</td>
            <td>{{ actionStatusLabel[a.status] }}</td>
            <td class="error">{{ a.dueDate }} ({{ a.daysOverdue }}일 지남)</td>
          </tr>
        </tbody>
      </table>
      <p v-else class="muted">기한 지난 조치 없음</p>
    </section>

    <!-- 4) 오늘 TBM과 높은 위험 평가 -->
    <section class="grid2">
      <div class="card">
        <strong>오늘 TBM {{ data.tbm.count }}건 · 참석 {{ data.tbm.attendeeCount }}명</strong>
        <ul v-if="data.tbm.logs.length">
          <li v-for="t in data.tbm.logs" :key="t.id"><RouterLink :to="`/tbm/${t.id}`">{{ t.companyName }} · {{ t.workContent }}</RouterLink></li>
        </ul>
        <p v-else class="muted">아직 TBM 기록 없음</p>
      </div>
      <div class="card">
        <strong>위험성 높음 이상 평가</strong>
        <ul v-if="data.highRisks.length">
          <li v-for="r in data.highRisks" :key="r.assessmentId">
            <RouterLink :to="`/risks/${r.assessmentId}`">{{ r.title }}</RouterLink> <span class="muted">{{ r.assessedOn }} · 높음 이상 {{ r.highCount }}개</span>
          </li>
        </ul>
        <p v-else class="muted">없음</p>
      </div>
    </section>
  </template>
</template>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: flex-end; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
h2 { margin: 0; }
.head p { margin: 4px 0 0; }
.tools { display: flex; gap: 8px; }
.tools select, .tools button { padding: 6px 10px; border: 1px solid var(--line); border-radius: 6px; background: #fff; }
section { margin-bottom: 14px; }
.grid3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 14px; }
.grid2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 14px; }
.row { display: flex; justify-content: space-between; }
.big { font-size: 26px; font-weight: 700; margin: 8px 0; }
.bar { height: 8px; background: var(--line); border-radius: 4px; overflow: hidden; }
.bar div { height: 100%; background: var(--warn); }
.bar div.full { background: var(--primary); }
.missing { margin: 10px 0 0; padding-left: 18px; font-size: 14px; }
.chips { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
.chip { padding: 4px 10px; border-radius: 999px; background: var(--bg); font-size: 14px; }
.chip.AVAILABLE { background: #e6f4ea; color: var(--primary); }
.chip.SUSPENDED { background: #fde8e8; color: var(--danger); }
.chip.PENDING_ENTRY { background: #fef3c7; color: var(--warn); }
ul { margin: 8px 0 0; padding-left: 18px; font-size: 14px; }
</style>
