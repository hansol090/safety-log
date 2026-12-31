<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getSites } from '@/api/dashboard'
import { getZones } from '@/api/zones'
import { createRisk, getRisk, resubmitRisk } from '@/api/risk'
import { riskLevelLabel, riskLevelOf } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 주소에 :id가 있으면 고쳐서 다시 제출, 없으면 새로 작성
const props = defineProps({ id: String })
const router = useRouter()
// 반려 의견 (고치기 화면에서 보여 줌)
const rejectComment = ref('')
// 고치기 화면에서 사업장을 채울 때 구역 선택이 지워지지 않도록 잠깐 기억해 둠
let keepZoneId = null
const sites = ref([])
const zones = ref([])
// 입력값
const siteId = ref('')
const zoneId = ref('')
const title = ref('')
// 항목 한 줄의 빈 값 (빈도·강도는 1부터)
const emptyItem = () => ({ task: '', hazard: '', frequency: 1, severity: 1, measure: '',
  residualFrequency: null, residualSeverity: null })
const items = ref([emptyItem()])
const error = ref('')
const saving = ref(false)

onMounted(async () => {
  sites.value = await getSites()
  if (props.id) {
    // 기존 평가 내용으로 채우기 (대책이 없던 항목은 빈 칸으로)
    const r = await getRisk(props.id)
    keepZoneId = r.zoneId ?? ''
    siteId.value = r.siteId
    title.value = r.title
    rejectComment.value = r.status === 'REJECTED' ? r.reviewComment : ''
    items.value = r.items.map((i) => ({ task: i.task, hazard: i.hazard, frequency: i.frequency,
      severity: i.severity, measure: i.measure ?? '', residualFrequency: i.residualFrequency,
      residualSeverity: i.residualSeverity }))
  } else if (sites.value.length === 1) {
    siteId.value = sites.value[0].id
  }
})
watch(siteId, async (id) => {
  zones.value = id ? await getZones(id) : []
  // 사업장을 바꾸면 구역은 다시 고르게 (처음 채울 때만 기존 구역 유지)
  zoneId.value = keepZoneId ?? ''
  keepZoneId = null
})

// 항목 하나의 점수·등급과 규칙 위반 (서버와 같은 규칙을 화면에서 먼저 알려 줌)
function check(item) {
  const score = item.frequency * item.severity
  const level = riskLevelOf(score)
  const needMeasure = level !== 'LOW'
  const hasMeasure = item.measure.trim() !== ''
  const residual = item.residualFrequency && item.residualSeverity
    ? item.residualFrequency * item.residualSeverity : null
  let problem = ''
  if (needMeasure && !hasMeasure) problem = "'보통' 이상은 감소 대책이 필요해요."
  else if (hasMeasure && residual == null) problem = '대책 후 빈도·강도를 골라 주세요.'
  else if (residual != null && residual >= score) problem = '대책 후 점수가 원래보다 낮아야 해요.'
  return { score, level, needMeasure, residual, residualLevel: residual ? riskLevelOf(residual) : null, problem }
}

// 하나라도 규칙 위반이 있으면 저장 버튼을 막음
const hasProblem = computed(() => items.value.some((i) => check(i).problem || !i.task.trim() || !i.hazard.trim()))

async function onSave() {
  error.value = ''
  saving.value = true
  try {
    const body = {
      siteId: siteId.value,
      zoneId: zoneId.value || null,
      title: title.value,
      items: items.value.map((i) => ({
        task: i.task, hazard: i.hazard, frequency: i.frequency, severity: i.severity,
        // 대책이 없으면 대책 후 점수도 보내지 않음
        measure: i.measure.trim() || null,
        residualFrequency: i.measure.trim() ? i.residualFrequency : null,
        residualSeverity: i.measure.trim() ? i.residualSeverity : null,
      })),
    }
    const saved = props.id ? await resubmitRisk(props.id, body) : await createRisk(body)
    router.push(`/risks/${saved.id}`)
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <RouterLink :to="id ? `/risks/${id}` : '/risks'" class="back">← 돌아가기</RouterLink>
  <h2>{{ id ? '고쳐서 다시 제출' : '위험성평가 작성' }}</h2>
  <p v-if="auth.is('CONTRACTOR')" class="muted small">제출하면 원청이 확인한 뒤 승인해요. 승인되면 다른 회사에도 공유돼요.</p>
  <p v-if="rejectComment" class="card reject">반려 의견: {{ rejectComment }}</p>
  <form class="form" @submit.prevent="onSave">
    <div class="card form">
      <label>제목 <input v-model="title" maxlength="100" required placeholder="예: 원자재 하역 작업 위험성평가" /></label>
      <label>사업장
        <select v-model="siteId" required>
          <option value="" disabled>선택</option>
          <option v-for="s in sites" :key="s.id" :value="s.id">{{ s.name }}</option>
        </select>
      </label>
      <label>대상 구역 (선택)
        <select v-model="zoneId">
          <option value="">선택 안 함</option>
          <option v-for="z in zones" :key="z.id" :value="z.id">{{ z.name }}</option>
        </select>
      </label>
    </div>

    <!-- 항목 카드: 빈도·강도를 고르면 점수와 등급이 바로 계산됨 -->
    <div v-for="(item, i) in items" :key="i" class="card form">
      <div class="row">
        <strong>항목 {{ i + 1 }}</strong>
        <button v-if="items.length > 1" type="button" class="btn" @click="items.splice(i, 1)">삭제</button>
      </div>
      <label>작업 <input v-model="item.task" maxlength="200" placeholder="예: 지게차 상하차" /></label>
      <label>위험 요인 <input v-model="item.hazard" maxlength="200" placeholder="예: 후진 중 보행자 충돌" /></label>
      <div class="grid">
        <label>빈도 (1~5)
          <select v-model.number="item.frequency"><option v-for="n in 5" :key="n" :value="n">{{ n }}</option></select>
        </label>
        <label>강도 (1~4)
          <select v-model.number="item.severity"><option v-for="n in 4" :key="n" :value="n">{{ n }}</option></select>
        </label>
        <div class="score">
          <span class="muted small">점수</span>
          <span>{{ check(item).score }} <span class="badge" :class="check(item).level">{{ riskLevelLabel[check(item).level] }}</span></span>
        </div>
      </div>
      <label>감소 대책 {{ check(item).needMeasure ? '(필수)' : '(선택)' }}
        <textarea v-model="item.measure" rows="2" maxlength="500"></textarea>
      </label>
      <!-- 대책을 쓰면 대책 후 빈도·강도 -->
      <div v-if="item.measure.trim()" class="grid">
        <label>대책 후 빈도
          <select v-model.number="item.residualFrequency"><option :value="null">선택</option><option v-for="n in 5" :key="n" :value="n">{{ n }}</option></select>
        </label>
        <label>대책 후 강도
          <select v-model.number="item.residualSeverity"><option :value="null">선택</option><option v-for="n in 4" :key="n" :value="n">{{ n }}</option></select>
        </label>
        <div v-if="check(item).residual" class="score">
          <span class="muted small">대책 후</span>
          <span>{{ check(item).residual }} <span class="badge" :class="check(item).residualLevel">{{ riskLevelLabel[check(item).residualLevel] }}</span></span>
        </div>
      </div>
      <p v-if="check(item).problem" class="error small">{{ check(item).problem }}</p>
    </div>

    <button type="button" class="btn" @click="items.push(emptyItem())">+ 항목 추가</button>
    <p v-if="error" class="error">{{ error }}</p>
    <button class="btn primary" :disabled="saving || hasProblem">{{ saving ? '저장 중…' : auth.is('CONTRACTOR') ? '제출' : '저장' }}</button>
  </form>
</template>

<style scoped>
h2 { margin: 8px 0 12px; }
.row { display: flex; justify-content: space-between; align-items: center; }
.grid { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 8px; align-items: end; }
.score { display: grid; gap: 4px; padding-bottom: 8px; }
.small { font-size: 13px; }
.reject { background: #fbe9ea; color: var(--danger); border-color: #f3cfd2; margin-bottom: 12px; }
</style>
