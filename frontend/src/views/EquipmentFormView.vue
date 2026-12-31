<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getSites } from '@/api/dashboard'
import {
  getEquipment, getEquipmentTypes, getCompanies, getApprovals,
  registerEquipment, applyEquipment, resubmitEquipment,
} from '@/api/equipment'
import { auth } from '@/stores/auth'

// 주소에 :id가 있으면 반려된 신청 고치기(재신청), 없으면 새로 등록
const props = defineProps({ id: String })
const router = useRouter()

// 관리자는 직접 등록(바로 반입 대기), 협력사는 등록 신청(승인 대기)
const isAdmin = computed(() => auth.is('ADMIN'))
const isEdit = computed(() => !!props.id)
const title = computed(() => (isEdit.value ? '고쳐서 다시 신청' : isAdmin.value ? '장비 직접 등록' : '장비 등록 신청'))

// 선택지
const sites = ref([])
const types = ref([])
const companies = ref([])
// 입력값
const form = ref({ siteId: '', typeId: '', manageNo: '', model: '', ownerCompanyId: '', legalInspectionDue: '' })
// 재신청일 때 보여 줄 최근 반려 사유
const rejectReason = ref('')
const error = ref('')
const saving = ref(false)

onMounted(async () => {
  try {
    // 사업장·장비 종류는 모두, 회사 목록은 관리자만 받을 수 있음
    const [s, t, c] = await Promise.all([
      getSites(), getEquipmentTypes(), isAdmin.value ? getCompanies() : Promise.resolve([]),
    ])
    sites.value = s
    types.value = t
    // 반입 회사는 협력사만 고를 수 있게 (원청 장비도 원청 회사로 등록 가능하도록 전체 표시)
    companies.value = c
    if (s.length === 1) form.value.siteId = s[0].id
    // 재신청이면 기존 값과 최근 반려 사유를 채움
    if (isEdit.value) {
      const [e, history] = await Promise.all([getEquipment(props.id), getApprovals(props.id)])
      form.value = { siteId: e.siteId, typeId: e.typeId, manageNo: e.manageNo, model: e.model ?? '',
        ownerCompanyId: e.ownerCompanyId, legalInspectionDue: e.legalInspectionDue ?? '' }
      rejectReason.value = [...history].reverse().find((h) => h.action === 'REJECTED')?.comment ?? ''
    }
  } catch (e) {
    error.value = e.message
  }
})

// 저장: 역할·화면에 따라 부를 API가 다름
async function onSave() {
  error.value = ''
  saving.value = true
  // 빈 칸은 null로 보내서 "입력 안 함"으로 처리
  const body = {
    siteId: form.value.siteId,
    typeId: form.value.typeId,
    manageNo: form.value.manageNo,
    model: form.value.model || null,
    legalInspectionDue: form.value.legalInspectionDue || null,
  }
  try {
    let saved
    if (isEdit.value) saved = await resubmitEquipment(props.id, body)
    else if (isAdmin.value) saved = await registerEquipment({ ...body, ownerCompanyId: form.value.ownerCompanyId })
    else saved = await applyEquipment(body)
    // 저장한 장비 상세로 이동
    router.push(`/equipment/${saved.id}`)
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <RouterLink :to="isEdit ? `/equipment/${id}` : '/equipment'" class="back">← 돌아가기</RouterLink>
  <h2>{{ title }}</h2>
  <p class="muted small">
    {{ isAdmin && !isEdit ? '직접 등록한 장비는 승인 없이 반입 대기가 되고, 반입 점검을 통과하면 사용할 수 있어요.'
      : '신청하면 원청(관리자·점검자)이 서류를 확인한 뒤 승인해요. 승인되면 QR이 발급되고 반입 점검을 받을 수 있어요.' }}
  </p>
  <p v-if="rejectReason" class="card reason">반려 사유: {{ rejectReason }}</p>

  <form class="card form" @submit.prevent="onSave">
    <label>사업장
      <select v-model="form.siteId" required>
        <option value="" disabled>선택</option>
        <option v-for="s in sites" :key="s.id" :value="s.id">{{ s.name }}</option>
      </select>
    </label>
    <label>장비 종류
      <select v-model="form.typeId" required>
        <option value="" disabled>선택</option>
        <option v-for="t in types" :key="t.id" :value="t.id">{{ t.name }}</option>
      </select>
    </label>
    <!-- 반입 회사: 관리자 직접 등록일 때만 고름 (협력사는 자기 회사로 자동) -->
    <label v-if="isAdmin && !isEdit">반입 회사
      <select v-model="form.ownerCompanyId" required>
        <option value="" disabled>선택</option>
        <option v-for="c in companies" :key="c.id" :value="c.id">{{ c.name }}</option>
      </select>
    </label>
    <label>관리번호 (영문·숫자·하이픈)
      <input v-model="form.manageNo" required maxlength="30" pattern="[A-Za-z0-9-]+" placeholder="예: FL-006" />
    </label>
    <label>모델명 (선택) <input v-model="form.model" maxlength="100" placeholder="예: 2.5톤 디젤" /></label>
    <label>법정 정기검사 만료일 (선택) <input v-model="form.legalInspectionDue" type="date" /></label>
    <p v-if="error" class="error">{{ error }}</p>
    <button class="btn primary" :disabled="saving">{{ saving ? '저장 중…' : isEdit ? '다시 신청' : isAdmin ? '등록' : '신청' }}</button>
  </form>
</template>

<style scoped>
h2 { margin: 8px 0 4px; }
.small { font-size: 13px; margin: 0 0 12px; }
.form { max-width: 520px; }
.reason { background: #fbe9ea; color: var(--danger); border-color: #f3cfd2; max-width: 520px; margin: 0 0 12px; }
</style>
