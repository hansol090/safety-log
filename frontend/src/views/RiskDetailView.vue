<script setup>
import { ref, computed, onMounted } from 'vue'
import { getRisk, approveRisk, rejectRisk } from '@/api/risk'
import { riskLevelLabel, riskStatusLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

const props = defineProps({ id: String })
const risk = ref(null)
const error = ref('')
// 반려 의견, 처리 중 여부, 처리 에러
const comment = ref('')
const busy = ref(false)
const actionError = ref('')

// 원청이 승인·반려할 차례인지
const canReview = computed(() => risk.value?.status === 'SUBMITTED' && auth.is('ADMIN', 'INSPECTOR'))
// 작성 회사가 고칠 수 있는지 (승인된 평가는 고칠 수 없음)
const canEdit = computed(() => risk.value && risk.value.status !== 'APPROVED'
  && risk.value.companyId === auth.user?.companyId)

// 불러오기
async function load() {
  try {
    risk.value = await getRisk(props.id)
  } catch (e) {
    error.value = e.message
  }
}
onMounted(load)

// 승인·반려 공통 처리 (응답으로 화면을 바로 갱신)
async function review(fn) {
  actionError.value = ''
  busy.value = true
  try {
    risk.value = await fn()
    comment.value = ''
  } catch (e) {
    actionError.value = e.message
  } finally {
    busy.value = false
  }
}
const onApprove = () => review(() => approveRisk(props.id))
const onReject = () => review(() => rejectRisk(props.id, comment.value))
</script>

<template>
  <RouterLink to="/risks" class="back">← 위험성평가 목록</RouterLink>
  <p v-if="error" class="error">{{ error }}</p>

  <template v-if="risk">
    <div class="card info">
      <div class="row">
        <h2>{{ risk.title }}</h2>
        <span class="badge" :class="risk.status">{{ riskStatusLabel[risk.status] }}</span>
      </div>
      <div class="muted">{{ risk.assessedOn }} · {{ risk.siteName }}{{ risk.zoneName ? ' · ' + risk.zoneName : '' }} · {{ risk.companyName }} {{ risk.assessorName }}</div>
      <div v-if="risk.status === 'APPROVED' && risk.reviewedByName" class="muted small">승인: {{ risk.reviewedByName }}</div>
    </div>

    <!-- 승인 대기: 원청은 승인·반려 -->
    <div v-if="risk.status === 'SUBMITTED'" class="card review">
      <strong>승인 대기</strong>
      <template v-if="canReview">
        <p class="muted small">위험 요인이 빠지지 않았는지, 대책이 현장에서 실제로 할 수 있는 것인지 확인해 주세요.</p>
        <div class="review-row">
          <button class="btn primary" :disabled="busy" @click="onApprove">승인</button>
          <input v-model="comment" maxlength="500" placeholder="반려 의견 (반려할 때 필수)" />
          <button class="btn" :disabled="busy || !comment.trim()" @click="onReject">반려</button>
        </div>
      </template>
      <p v-else class="muted small">원청이 확인하고 있어요. 승인되면 다른 회사에도 공유돼요.</p>
    </div>
    <!-- 반려: 의견 표시 -->
    <div v-if="risk.status === 'REJECTED'" class="card review rejected">
      <strong>반려됨</strong>
      <p class="small">의견: {{ risk.reviewComment }} ({{ risk.reviewedByName }})</p>
    </div>
    <RouterLink v-if="canEdit" :to="`/risks/${id}/edit`" class="btn primary edit">고쳐서 다시 제출</RouterLink>
    <p v-if="actionError" class="error">{{ actionError }}</p>
    <!-- 항목: 원래 점수 → 대책 → 대책 후 점수 -->
    <div class="table-wrap card">
      <table>
        <thead><tr><th>#</th><th>작업</th><th>위험 요인</th><th>빈도×강도</th><th>감소 대책</th><th>대책 후</th></tr></thead>
        <tbody>
          <tr v-for="i in risk.items" :key="i.seq">
            <td>{{ i.seq }}</td>
            <td>{{ i.task }}</td>
            <td>{{ i.hazard }}</td>
            <td>{{ i.frequency }}×{{ i.severity }}={{ i.score }} <span class="badge" :class="i.level">{{ riskLevelLabel[i.level] }}</span></td>
            <td>{{ i.measure || '-' }}</td>
            <td>
              <template v-if="i.residualScore">{{ i.residualScore }} <span class="badge" :class="i.residualLevel">{{ riskLevelLabel[i.residualLevel] }}</span></template>
              <template v-else>-</template>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>
</template>

<style scoped>
.info { display: grid; gap: 4px; margin: 8px 0 12px; }
h2 { margin: 0; }
.row { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.small { font-size: 13px; }
.review { display: grid; gap: 8px; margin-bottom: 12px; }
.review p { margin: 0; }
.review-row { display: flex; gap: 8px; flex-wrap: wrap; }
.review-row input { flex: 1; min-width: 180px; padding: 8px 10px; border: 1px solid var(--line); border-radius: 10px; }
.rejected { border-color: #f3cfd2; }
.edit { margin-bottom: 12px; }
.table-wrap { overflow-x: auto; padding: 0; }
</style>
