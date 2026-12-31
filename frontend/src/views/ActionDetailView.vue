<script setup>
import { ref, computed, onMounted } from 'vue'
import { getAction, assignAction, startAction, completeAction, verifyAction, rejectAction } from '@/api/actions'
import { getCompanies } from '@/api/equipment'
import { uploadPhoto } from '@/api/files'
import { actionStatusLabel } from '@/utils/labels'
import { auth } from '@/stores/auth'

// 주소의 :id
const props = defineProps({ id: String })

// 조치 상세 (이력 포함)
const action = ref(null)
// 입력값: 조치 내용, 사진, 확인·반려 의견
const note = ref('')
const photo = ref(null)
const comment = ref('')
// 할당 입력값: 담당 회사, 기한(기본 3일 뒤), 지시사항, 회사 선택지
const assignCompanyId = ref('')
const dueDate = ref(dateAfter(3))
const instruction = ref('')
const companies = ref([])
// 진행 중, 에러
const busy = ref(false)
const error = ref('')

// 오늘부터 n일 뒤 날짜 (YYYY-MM-DD, 이 컴퓨터 시간 기준)
function dateAfter(n) {
  const d = new Date()
  d.setDate(d.getDate() + n)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

// 불러오기 (미할당이면 원청에게 회사 선택지를 받고, 장비 조치면 반입 회사를 기본으로 고름)
async function load() {
  action.value = await getAction(props.id)
  if (action.value.status === 'UNASSIGNED' && canReview.value) {
    if (!companies.value.length) companies.value = await getCompanies()
    assignCompanyId.value = action.value.ownerCompanyId ?? ''
  }
}
onMounted(() => load().catch((e) => (error.value = e.message)))

// 누가 무엇을 할 수 있는지 (서버 규칙과 같게: 착수·조치완료는 담당 회사·관리자, 확인·반려는 원청)
// 협력사는 자기 회사 조치만 볼 수 있으므로, 보고 있다면 담당 회사
const canWork = computed(() => auth.is('CONTRACTOR', 'ADMIN'))
const canReview = computed(() => auth.is('ADMIN', 'INSPECTOR'))

// 버튼 공통: 서버 호출 → 성공하면 다시 불러오기, 실패하면 서버 문구 보여 주기
async function run(fn) {
  busy.value = true
  error.value = ''
  try {
    await fn()
    comment.value = ''
    await load()
  } catch (e) {
    // 예: 다른 사람이 먼저 처리해서 409 (낙관적 락), 반려 사유 없음 400
    error.value = e.message
  } finally {
    busy.value = false
  }
}

// 사진 고르기 (파일 선택 칸이 바뀌면)
function onPick(event) {
  photo.value = event.target.files[0] ?? null
}

// 조치완료: 사진이 있으면 먼저 올리고 받은 ID를 붙여 보냄
function onComplete() {
  return run(async () => {
    const uploaded = photo.value ? await uploadPhoto(photo.value) : null
    await completeAction(props.id, note.value.trim(), uploaded?.id ?? null)
    note.value = ''
    photo.value = null
  })
}

// 날짜·시각 보기 좋게 (2026-12-28T15:04:00 → 2026-12-28 15:04)
function time(t) {
  return t ? t.replace('T', ' ').slice(0, 16) : ''
}
</script>

<template>
  <RouterLink to="/actions" class="back">← 조치 목록</RouterLink>
  <p v-if="error && !action" class="error">{{ error }}</p>

  <template v-if="action">
    <div class="card info">
      <div class="row">
        <h2>{{ action.itemContent }}</h2>
        <span class="badge" :class="action.status">{{ actionStatusLabel[action.status] }}</span>
      </div>
      <!-- 대상: 장비면 장비 상세로, 구역이면 구역 이름 -->
      <div>
        <RouterLink v-if="action.equipmentId" :to="`/equipment/${action.equipmentId}`">{{ action.manageNo }}</RouterLink>
        <span v-else>구역 {{ action.zoneName }}</span>
        · {{ action.siteName }}
        <template v-if="action.assigneeCompanyName"> · 담당 {{ action.assigneeCompanyName }}</template>
      </div>
      <div v-if="action.dueDate" :class="{ error: action.overdue }">기한 {{ action.dueDate }}{{ action.overdue ? ' (지남)' : '' }}</div>
      <div v-if="action.instruction" class="box"><span class="muted">지시사항</span> {{ action.instruction }}</div>
      <div class="box"><span class="muted">불량 사유</span> {{ action.failNote }}</div>
      <img v-if="action.failPhotoUrl" :src="action.failPhotoUrl" alt="불량 사진" />
      <template v-if="action.actionNote">
        <div class="box"><span class="muted">조치 내용</span> {{ action.actionNote }}</div>
        <img v-if="action.actionPhotoUrl" :src="action.actionPhotoUrl" alt="조치 사진" />
      </template>
    </div>

    <!-- 지금 상태에서 할 수 있는 일 -->
    <div class="card todo">
      <!-- 미할당 → 할당 (원청) -->
      <template v-if="action.status === 'UNASSIGNED'">
        <template v-if="canReview">
          <p>조치를 맡을 회사와 기한을 정해 주세요. 할당하면 그 회사 목록에 '요청'으로 나타나요.</p>
          <label>담당 회사
            <select v-model="assignCompanyId">
              <option value="" disabled>선택</option>
              <option v-for="c in companies" :key="c.id" :value="c.id">
                {{ c.name }}{{ c.id === action.ownerCompanyId ? ' (반입 회사)' : '' }}
              </option>
            </select>
          </label>
          <label>기한 <input v-model="dueDate" type="date" :min="dateAfter(0)" /></label>
          <label>지시사항 (선택)
            <textarea v-model="instruction" rows="2" maxlength="500" placeholder="예: 부품 교체 후 시운전 사진 첨부"></textarea>
          </label>
          <button class="btn primary" :disabled="busy || !assignCompanyId || !dueDate"
            @click="run(() => assignAction(id, assignCompanyId, dueDate, instruction))">할당</button>
        </template>
      </template>

      <!-- 요청 → 착수 -->
      <template v-else-if="action.status === 'REQUESTED'">
        <p v-if="canWork">조치를 시작하면 상태가 '조치중'으로 바뀌어요.</p>
        <button v-if="canWork" class="btn primary" :disabled="busy" @click="run(() => startAction(id))">착수</button>
        <p v-else class="muted">담당 회사가 착수하기를 기다리는 중이에요.</p>
      </template>

      <!-- 조치중 → 조치완료 (내용 필수, 사진 선택) -->
      <template v-else-if="action.status === 'IN_PROGRESS'">
        <template v-if="canWork">
          <label>조치 내용 (필수)
            <textarea v-model="note" rows="3" maxlength="500" placeholder="예: 브레이크 패드 교체, 시운전 이상 없음"></textarea>
          </label>
          <label>조치 사진 (선택)
            <input type="file" accept="image/*" capture="environment" @change="onPick" />
          </label>
          <button class="btn primary" :disabled="busy || !note.trim()" @click="onComplete">조치완료 올리기</button>
        </template>
        <p v-else class="muted">담당 회사가 조치하는 중이에요.</p>
      </template>

      <!-- 조치완료 → 확인완료 또는 반려 -->
      <template v-else-if="action.status === 'DONE'">
        <template v-if="canReview">
          <label>의견 (반려할 때는 필수)
            <textarea v-model="comment" rows="2" maxlength="500"></textarea>
          </label>
          <div class="buttons">
            <button class="btn primary" :disabled="busy" @click="run(() => verifyAction(id, comment))">확인완료</button>
            <button class="btn danger" :disabled="busy || !comment.trim()" @click="run(() => rejectAction(id, comment))">반려</button>
          </div>
        </template>
        <p v-else class="muted">원청이 확인하기를 기다리는 중이에요.</p>
      </template>

      <p v-else class="muted">확인이 끝난 조치예요.{{ action.equipmentId ? ' 장비의 다른 조치가 모두 끝나면 장비가 다시 사용 가능해져요.' : '' }}</p>
      <p v-if="error" class="error">{{ error }}</p>
    </div>

    <!-- 상태 변경 이력 (추가만 되고 고칠 수 없음) -->
    <h3>이력</h3>
    <ol class="timeline">
      <li v-for="(h, i) in action.histories" :key="i">
        <strong>{{ h.fromStatus ? actionStatusLabel[h.fromStatus] + ' → ' : '' }}{{ actionStatusLabel[h.toStatus] }}</strong>
        <span class="muted"> · {{ h.changedByName }} · {{ time(h.changedAt) }}</span>
        <div v-if="h.comment">{{ h.comment }}</div>
      </li>
    </ol>
  </template>
  <p v-else-if="!error" class="muted">불러오는 중…</p>
</template>

<style scoped>
.info { display: grid; gap: 6px; margin-top: 8px; }
.row { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
h2 { margin: 0; }
h3 { margin: 20px 0 8px; }
.box { background: var(--bg); padding: 8px 10px; border-radius: 10px; }
img { max-width: 100%; max-height: 260px; border-radius: 10px; object-fit: contain; }
.todo { display: grid; gap: 10px; margin-top: 12px; }
.todo p { margin: 0; }
label { display: grid; gap: 4px; font-size: 14px; }
select, input[type="date"] { padding: 9px 10px; border: 1px solid var(--line); border-radius: 10px; background: #fff; font: inherit; }
textarea { width: 100%; padding: 10px; border: 1px solid var(--line); border-radius: 10px; font: inherit; }
.buttons { display: flex; gap: 8px; }
.btn.danger { border-color: var(--danger); color: var(--danger); }
.timeline { padding-left: 18px; font-size: 14px; display: grid; gap: 8px; }
</style>
