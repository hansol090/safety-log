<script setup>
import { ref, onMounted } from 'vue'
import { getEquipment, getInspectionForm, getInspectionHistory } from '@/api/equipment'
import { equipmentStatusLabel, cycleLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 주소의 :id (라우터가 props로 넘겨 줌)
const props = defineProps({ id: String })

// 장비 정보, 주기별 점검 상태, 점검 이력
const equipment = ref(null)
const forms = ref([])
const history = ref([])
const error = ref('')

// 화면에 보여 줄 주기 순서
const CYCLES = ['ENTRY', 'DAILY', 'WEEKLY', 'MONTHLY']

onMounted(async () => {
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
  } catch (e) {
    // 다른 회사 장비거나 없는 장비면 404 문구
    error.value = e.message
  }
})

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

    <!-- 주기별 점검: 할 수 있으면 버튼, 완료·불가면 이유 -->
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
</style>
