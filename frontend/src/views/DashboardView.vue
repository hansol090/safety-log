<script setup>
import { ref, computed, onMounted, watch } from 'vue'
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

// 맨 위 숫자 타일 (참고 디자인의 요약 카드 줄)
const tiles = computed(() => {
  if (!data.value) return []
  const daily = data.value.inspections.find((c) => c.cycle === 'DAILY')
  const open = Object.values(data.value.openActions).reduce((a, b) => a + b, 0)
  return [
    { label: '오늘 일일 점검', value: daily ? `${daily.doneCount}/${daily.targetCount}` : '-', sub: '대 완료', tone: daily && daily.doneCount < daily.targetCount ? 'warn' : 'ok' },
    { label: '사용 중지 장비', value: data.value.equipmentStatus.SUSPENDED ?? 0, sub: '대', tone: data.value.equipmentStatus.SUSPENDED ? 'danger' : 'ok' },
    { label: '끝나지 않은 조치', value: open, sub: '건', tone: open ? 'warn' : 'ok' },
    { label: '기한 지난 조치', value: data.value.overdueActions.length, sub: '건', tone: data.value.overdueActions.length ? 'danger' : 'ok' },
    { label: '오늘 TBM', value: data.value.tbm.count, sub: `건 · ${data.value.tbm.attendeeCount}명`, tone: 'plain' },
  ]
})

// 승인 대기 장비 수 (협력사가 신청한 것)
const pendingApprovals = computed(() => data.value?.equipmentStatus.APPROVAL_PENDING ?? 0)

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
    <!-- 0) 요약 숫자 -->
    <!-- 원청에게만: 협력사가 올린 장비 등록 신청이 있으면 바로 승인 대기 목록으로 -->
    <RouterLink v-if="pendingApprovals && !auth.is('CONTRACTOR')" to="/equipment?status=APPROVAL_PENDING"
      class="card pending">장비 등록 승인 대기 <strong>{{ pendingApprovals }}</strong>건 · 확인하기 →</RouterLink>
    <!-- 조치 미할당: 원청이 담당 회사를 정해야 하는 점검 불량 -->
    <RouterLink v-if="data.openActions.UNASSIGNED && !auth.is('CONTRACTOR')" to="/actions?status=UNASSIGNED"
      class="card pending rejected">할당이 필요한 조치 <strong>{{ data.openActions.UNASSIGNED }}</strong>건 · 할당하기 →</RouterLink>
    <!-- 위험성평가: 원청에게는 승인 대기, 협력사에게는 반려된 자기 회사 평가 -->
    <RouterLink v-if="data.riskReview.submitted && !auth.is('CONTRACTOR')" to="/risks?status=SUBMITTED"
      class="card pending">위험성평가 승인 대기 <strong>{{ data.riskReview.submitted }}</strong>건 · 확인하기 →</RouterLink>
    <RouterLink v-if="data.riskReview.rejected && auth.is('CONTRACTOR')" to="/risks?status=REJECTED"
      class="card pending rejected">반려된 위험성평가 <strong>{{ data.riskReview.rejected }}</strong>건 · 고쳐서 다시 제출하기 →</RouterLink>

    <section class="tiles">
      <div v-for="t in tiles" :key="t.label" class="card tile" :class="t.tone">
        <span class="muted">{{ t.label }}</span>
        <div><strong>{{ t.value }}</strong> <small class="muted">{{ t.sub }}</small></div>
      </div>
    </section>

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
            <span class="muted sub">{{ m.typeName }} · {{ m.ownerCompanyName }}</span>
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
            <td>
              <RouterLink v-if="a.equipmentId" :to="`/equipment/${a.equipmentId}`">{{ a.manageNo }}</RouterLink>
              <span v-else>구역 {{ a.zoneName }}</span>
            </td>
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
.tiles { display: grid; grid-template-columns: repeat(auto-fit, minmax(130px, 1fr)); gap: 12px; }
.tile { display: grid; gap: 6px; padding: 14px 16px; border-top: 3px solid var(--line); }
.tile span { font-size: 13px; }
.tile strong { font-size: 26px; letter-spacing: -0.02em; }
.tile.ok { border-top-color: var(--ok); }
.tile.warn { border-top-color: var(--warn); }
.tile.danger { border-top-color: var(--danger); }
.tile.danger strong { color: var(--danger); }
.head { display: flex; justify-content: space-between; align-items: flex-end; gap: 12px; flex-wrap: wrap; margin-bottom: 12px; }
h2 { margin: 0; }
.head p { margin: 4px 0 0; }
.tools { display: flex; gap: 8px; }
.tools select, .tools button { padding: 8px 12px; border: 1px solid var(--line); border-radius: 10px; background: #fff; }
section { margin-bottom: 14px; }
.grid3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 14px; }
.grid2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 14px; }
.row { display: flex; justify-content: space-between; }
.big { font-size: 26px; font-weight: 700; margin: 8px 0; }
.bar { height: 8px; background: var(--line); border-radius: 4px; overflow: hidden; }
.bar div { height: 100%; background: var(--warn); }
.bar div.full { background: var(--ok); }
.missing { margin: 10px 0 0; padding-left: 18px; font-size: 14px; }
.missing .sub { margin-left: 6px; }
.chips { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
.chip { padding: 4px 12px; border-radius: 999px; background: #f4f0eb; font-size: 13px; }
.chip.AVAILABLE { background: #e7f3ec; color: var(--ok); }
.chip.SUSPENDED { background: #fde8e8; color: var(--danger); }
.chip.PENDING_ENTRY { background: #fef3c7; color: var(--warn); }
.chip.APPROVAL_PENDING { background: #e8eefb; color: #3b5bae; }
.chip.REJECTED { background: #fde8e8; color: var(--danger); }
.pending.rejected { color: var(--danger); background: #fbe9ea; border-color: #f3cfd2; }
.pending { display: block; margin-bottom: 12px; color: #3b5bae; text-decoration: none; background: #eef2fc; border-color: #d6def5; }
ul { margin: 8px 0 0; padding-left: 18px; font-size: 14px; }
</style>
