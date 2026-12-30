<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getSites } from '@/api/dashboard'
import { getZones } from '@/api/zones'
import { createTbm } from '@/api/tbm'
import { uploadPhoto } from '@/api/files'
import { auth } from '@/stores/auth'

const router = useRouter()
// 사업장·구역 선택지
const sites = ref([])
const zones = ref([])
// 입력값
const siteId = ref('')
const zoneId = ref('')
const workContent = ref('')
const hazards = ref('')
const photo = ref(null)
// 참석자 (소속 기본값은 내 회사)
const attendees = ref([{ name: '', companyName: auth.user.companyName }])
const error = ref('')
const saving = ref(false)

onMounted(async () => {
  sites.value = await getSites()
  // 사업장이 하나면 미리 골라 둠
  if (sites.value.length === 1) siteId.value = sites.value[0].id
})

// 사업장을 바꾸면 그 사업장의 구역 목록으로
watch(siteId, async (id) => {
  zoneId.value = ''
  zones.value = id ? await getZones(id) : []
})

// 참석자 한 줄 추가·삭제
function addRow() {
  attendees.value.push({ name: '', companyName: auth.user.companyName })
}
function removeRow(i) {
  attendees.value.splice(i, 1)
}

// 저장: 사진이 있으면 먼저 올리고, 이름이 빈 줄은 빼고 보냄
async function onSave() {
  error.value = ''
  saving.value = true
  try {
    const uploaded = photo.value ? await uploadPhoto(photo.value) : null
    const saved = await createTbm({
      siteId: siteId.value,
      zoneId: zoneId.value || null,
      workContent: workContent.value,
      hazards: hazards.value,
      photoFileId: uploaded?.id ?? null,
      attendees: attendees.value.filter((a) => a.name.trim())
        .map((a) => ({ name: a.name.trim(), companyName: a.companyName.trim() })),
    })
    router.push(`/tbm/${saved.id}`)
  } catch (e) {
    // 예: 이미 참석자로 등록된 사람이에요. (같은 이름·소속 두 번)
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <RouterLink to="/tbm" class="back">← TBM 목록</RouterLink>
  <h2>오늘 TBM 작성</h2>
  <form class="card form" @submit.prevent="onSave">
    <label>사업장
      <select v-model="siteId" required>
        <option value="" disabled>선택</option>
        <option v-for="s in sites" :key="s.id" :value="s.id">{{ s.name }}</option>
      </select>
    </label>
    <label>작업 구역 (선택)
      <select v-model="zoneId">
        <option value="">선택 안 함</option>
        <option v-for="z in zones" :key="z.id" :value="z.id">{{ z.name }}</option>
      </select>
    </label>
    <label>오늘 작업 내용
      <textarea v-model="workContent" rows="2" maxlength="500" required placeholder="예: 지게차로 원자재 하역"></textarea>
    </label>
    <label>위험 요인과 대책
      <textarea v-model="hazards" rows="3" maxlength="1000" required
        placeholder="예: 후진 중 보행자 충돌 → 유도자 배치, 작업 구역 출입 통제"></textarea>
    </label>

    <!-- 참석자: 이름 + 소속 한 줄씩 -->
    <div>
      <div class="row"><strong>참석자</strong><button type="button" class="btn" @click="addRow">+ 한 명 추가</button></div>
      <div v-for="(a, i) in attendees" :key="i" class="attendee">
        <input v-model="a.name" maxlength="30" placeholder="이름" />
        <input v-model="a.companyName" maxlength="100" placeholder="소속" />
        <button v-if="attendees.length > 1" type="button" class="btn" @click="removeRow(i)">삭제</button>
      </div>
    </div>

    <label>회의 사진 (선택)
      <input type="file" accept="image/*" capture="environment" @change="photo = $event.target.files[0] ?? null" />
    </label>
    <p v-if="error" class="error">{{ error }}</p>
    <button class="btn primary" :disabled="saving">{{ saving ? '저장 중…' : '저장' }}</button>
  </form>
</template>

<style scoped>
h2 { margin: 8px 0 12px; }
.row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.attendee { display: grid; grid-template-columns: 1fr 1fr auto; gap: 6px; margin-bottom: 6px; }
</style>
