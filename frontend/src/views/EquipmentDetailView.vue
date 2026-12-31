<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  getEquipment, getInspectionForm, getInspectionHistory, getApprovals,
  approveEquipment, rejectEquipment, getQrImage,
} from '@/api/equipment'
import { equipmentStatusLabel, cycleLabel, approvalActionLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 주소의 :id (라우터가 props로 넘겨 줌)
const props = defineProps({ id: String })

// 장비 정보, 주기별 점검 상태, 점검 이력
const equipment = ref(null)
const forms = ref([])
const history = ref([])
const approvals = ref([])
const error = ref('')
// 반려 사유 입력, 처리 중 여부, 처리 에러
const reason = ref('')
const busy = ref(false)
const actionError = ref('')
// QR 이미지 주소 (브라우저 안의 임시 주소)
const qrUrl = ref('')

// 원청 승인을 거친 장비인지 (승인 전·반려면 점검·QR 없음)
const approved = computed(() => equipment.value && !['APPROVAL_PENDING', 'REJECTED'].includes(equipment.value.status))
// 원청(관리자·점검자)이 승인·반려할 차례인지
const canReview = computed(() => equipment.value?.status === 'APPROVAL_PENDING' && auth.is('ADMIN', 'INSPECTOR'))
// 협력사가 반려된 신청을 고칠 수 있는지
const canResubmit = computed(() => equipment.value?.status === 'REJECTED' && auth.is('CONTRACTOR'))
// 가장 최근 반려 사유
const lastReject = computed(() => [...approvals.value].reverse().find((a) => a.action === 'REJECTED'))

// 화면에 보여 줄 주기 순서
const CYCLES = ['ENTRY', 'DAILY', 'WEEKLY', 'MONTHLY']

// 화면 데이터 불러오기 (승인·반려 후에도 다시 부름)
async function load() {
  try {
    // 장비·이력·주기별 점검 화면 정보를 동시에 요청 (하나씩 기다리지 않게)
    const [e, h, ...f] = await Promise.all([
      getEquipment(props.id),
      getInspectionHistory(props.id),
      // 점검표가 없는 주기는 404가 오므로 null로 바꿔서 빼기
      ...CYCLES.map((c) => getInspectionForm(props.id, c).then((r) => ({ cycle: c, ...r })).catch(() => null)),
    ])
    equipment.value = e
    history.value = h
    forms.value = f.filter(Boolean)
    approvals.value = await getApprovals(props.id)
  } catch (e) {
    // 다른 회사 장비거나 없는 장비면 404 문구
    error.value = e.message
  }
}
onMounted(load)

// 승인·반려 공통 처리 (끝나면 다시 불러와 상태·이력 갱신)
async function review(fn) {
  actionError.value = ''
  busy.value = true
  try {
    await fn()
    reason.value = ''
    await load()
  } catch (e) {
    actionError.value = e.message
  } finally {
    busy.value = false
  }
}
const onApprove = () => review(() => approveEquipment(props.id))
const onReject = () => review(() => rejectEquipment(props.id, reason.value))

// QR 라벨 보기 (관리자만 서버에서 받을 수 있음)
async function showQr() {
  actionError.value = ''
  try {
    qrUrl.value = URL.createObjectURL(await getQrImage(props.id))
  } catch (e) {
    actionError.value = e.message
  }
}

// QR 라벨 인쇄: 라벨만 담은 새 창을 열어 인쇄
function printQr() {
  const w = window.open('', '_blank', 'width=420,height=520')
  if (!w) return
  const no = equipment.value.manageNo
  w.document.write(`<title>${no} QR</title><div style="text-align:center;font-family:sans-serif">
    <img src="${qrUrl.value}" style="width:260px"><h2 style="margin:4px 0">${no}</h2>
    <div>${equipment.value.typeName} · ${equipment.value.ownerCompanyName}</div></div>`)
  w.document.close()
  // 이미지가 다 그려진 뒤 인쇄 창 열기
  w.onload = () => w.print()
}

// 반입 점검은 원청만 (협력사가 누르면 서버가 403을 주므로 버튼을 미리 숨김)
function roleAllowed(f) {
  return !(f.cycle === 'ENTRY' && auth.is('CONTRACTOR'))
}

// 지금 점검하기 버튼을 보여 줄지
function canInspect(f) {
  return !f.alreadyInspected && f.inspectable && roleAllowed(f)
}

// 주기 카드의 상태 문구
function stateText(f) {
  if (f.alreadyInspected) return '이번 기간 완료'
  if (!roleAllowed(f)) return '원청이 하는 점검'
  if (!f.inspectable) return '지금 상태에서는 점검 불가'
  return '점검 필요'
}
</script>

<template>
  <RouterLink to="/equipment" class="back">← 장비 목록</RouterLink>
  <p v-if="error" class="error">{{ error }}</p>

  <template v-else-if="equipment">
    <div class="card info">
      <div class="row">
        <h2>{{ equipment.manageNo }}</h2>
        <span class="badge" :class="equipment.status">{{ equipmentStatusLabel[equipment.status] }}</span>
      </div>
      <div class="muted">{{ equipment.typeName }} · {{ equipment.model || '모델 미등록' }}</div>
      <div class="muted">{{ equipment.ownerCompanyName }} · {{ equipment.siteName }}</div>
      <div v-if="equipment.legalInspectionDue" class="muted">정기검사 만료 {{ equipment.legalInspectionDue }}</div>
    </div>

    <!-- 승인 대기: 원청은 승인·반려, 협력사는 기다림 안내 -->
    <div v-if="equipment.status === 'APPROVAL_PENDING'" class="card review">
      <strong>등록 승인 대기</strong>
      <p class="muted small">서류(안전검사 증명서, 보험 등)를 확인한 뒤 승인하면 QR이 발급되고 반입 점검을 받을 수 있어요.</p>
      <template v-if="canReview">
        <div class="review-row">
          <button class="btn primary" :disabled="busy" @click="onApprove">승인</button>
          <input v-model="reason" maxlength="500" placeholder="반려 사유 (반려할 때 필수)" />
          <button class="btn" :disabled="busy || !reason.trim()" @click="onReject">반려</button>
        </div>
      </template>
      <p v-else class="muted small">원청이 확인하고 있어요.</p>
    </div>
    <!-- 반려: 사유와 재신청 버튼 -->
    <div v-if="equipment.status === 'REJECTED'" class="card review rejected">
      <strong>반려됨</strong>
      <p v-if="lastReject" class="small">사유: {{ lastReject.comment }} ({{ lastReject.actedByName }})</p>
      <RouterLink v-if="canResubmit" :to="`/equipment/${id}/edit`" class="btn primary">고쳐서 다시 신청</RouterLink>
    </div>
    <p v-if="actionError" class="error">{{ actionError }}</p>

    <!-- QR 라벨: 관리자, 승인된 장비만 -->
    <div v-if="approved && auth.is('ADMIN') && equipment.status !== 'REMOVED'" class="qr">
      <button v-if="!qrUrl" class="btn" @click="showQr">QR 라벨 보기</button>
      <div v-else class="card qr-card">
        <img :src="qrUrl" alt="장비 QR" />
        <strong>{{ equipment.manageNo }}</strong>
        <button class="btn" @click="printQr">인쇄</button>
      </div>
    </div>

    <!-- 주기별 점검: 할 수 있으면 버튼, 완료·불가면 이유 (승인된 장비만) -->
    <template v-if="approved">
    <h3>점검</h3>
    <div class="cycles">
      <div v-for="f in forms" :key="f.cycle" class="card cycle">
        <strong>{{ cycleLabel[f.cycle] }} 점검</strong>
        <span class="muted small">{{ f.periodKey }} · {{ stateText(f) }}</span>
        <RouterLink v-if="canInspect(f)" :to="`/equipment/${id}/inspect/${f.cycle}`"
          class="btn primary">점검하기</RouterLink>
      </div>
      <p v-if="!forms.length" class="muted">이 장비 종류에 사용 중인 점검표가 없어요.</p>
    </div>

    <h3>점검 이력</h3>
    <table v-if="history.length" class="card">
      <thead><tr><th>일시</th><th>주기</th><th>결과</th><th>점검자</th></tr></thead>
      <tbody>
        <tr v-for="h in history" :key="h.id">
          <td>{{ h.inspectedAt.replace('T', ' ').slice(0, 16) }}</td>
          <td>{{ cycleLabel[h.cycle] }}</td>
          <td><span class="badge" :class="h.result">{{ h.result === 'PASS' ? '양호' : '불량' }}</span></td>
          <td>{{ h.inspectorName }}</td>
        </tr>
      </tbody>
    </table>
    <p v-else class="muted">아직 점검 기록이 없어요.</p>
    </template>

    <!-- 승인 이력: 신청·반려·재신청·승인 -->
    <h3>등록·승인 이력</h3>
    <ul v-if="approvals.length" class="card approvals">
      <li v-for="a in approvals" :key="a.id">
        <span class="badge" :class="a.action">{{ approvalActionLabel[a.action] }}</span>
        {{ a.actedByName }} · {{ a.actedAt.replace('T', ' ').slice(0, 16) }}
        <span v-if="a.comment" class="muted">— {{ a.comment }}</span>
      </li>
    </ul>
    <p v-else class="muted">기록이 없어요. (승인 기능 전에 등록된 장비)</p>
  </template>
  <p v-else class="muted">불러오는 중…</p>
</template>

<style scoped>
.info { display: grid; gap: 4px; margin-top: 8px; }
.row { display: flex; justify-content: space-between; align-items: center; }
h2 { margin: 0; }
h3 { margin: 20px 0 8px; }
.cycles { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 12px; }
.cycle { display: grid; gap: 8px; }
.cycle .btn { text-align: center; text-decoration: none; }
.small { font-size: 13px; }
.review { display: grid; gap: 8px; margin-top: 12px; }
.review p { margin: 0; }
.review-row { display: flex; gap: 8px; flex-wrap: wrap; }
.review-row input { flex: 1; min-width: 180px; padding: 8px 10px; border: 1px solid var(--line); border-radius: 10px; }
.rejected { border-color: #f3cfd2; }
.rejected .btn { justify-self: start; }
.qr { margin-top: 12px; }
.qr-card { display: inline-grid; gap: 6px; justify-items: center; }
.qr-card img { width: 180px; height: 180px; }
.approvals { list-style: none; margin: 0; padding: 12px 18px; display: grid; gap: 8px; font-size: 14px; }
.badge.APPROVED { background: #e7f3ec; color: var(--ok); }
.badge.REQUESTED, .badge.RESUBMITTED { background: #e8eefb; color: #3b5bae; }
</style>
