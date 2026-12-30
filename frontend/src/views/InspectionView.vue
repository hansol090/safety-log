<script setup>
import { ref, computed, onMounted } from 'vue'
import { getInspectionForm, saveInspection } from '@/api/equipment'
import { getZoneForm, saveZoneInspection } from '@/api/zones'
import { uploadPhoto } from '@/api/files'
import { cycleLabel } from '@/utils/labels'

// 주소의 :id, :cycle과 대상 종류(kind: 'equipment' 또는 'zone', 라우터가 넣어 줌)
const props = defineProps({ id: String, cycle: String, kind: { type: String, default: 'equipment' } })
const isZone = props.kind === 'zone'

// 장비·구역 응답 모양이 조금 달라서 화면이 쓰는 모양 하나로 맞춤
async function loadForm() {
  if (isZone) {
    const f = await getZoneForm(props.id, props.cycle)
    // 구역은 상태 규칙이 없어 언제나 점검 가능 (같은 기간 중복만 막음)
    return { name: `${f.siteName} ${f.zoneName}`, periodKey: f.periodKey, alreadyInspected: f.done,
      inspectable: true, template: f.template }
  }
  const f = await getInspectionForm(props.id, props.cycle)
  return { ...f, name: f.manageNo }
}
// 저장도 대상에 맞는 API로
const save = isZone ? saveZoneInspection : saveInspection
// 돌아갈 화면
const backTo = isZone ? '/zones' : `/equipment/${props.id}`

// 점검 화면 정보 (점검표 항목 포함)
const form = ref(null)
// 항목별 답: { seq: { ok: true/false/null, note: '', photo: 파일 또는 null } }
const answers = ref({})
// 전체 메모
const memo = ref('')
// 저장 결과 (저장하면 결과 화면으로 바뀜)
const result = ref(null)
const error = ref('')
const saving = ref(false)

onMounted(async () => {
  try {
    form.value = await loadForm()
    // 항목마다 아직 안 고른 상태(null)로 시작
    for (const item of form.value.template.items) {
      answers.value[item.seq] = { ok: null, note: '', photo: null }
    }
  } catch (e) {
    error.value = e.message
  }
})

// 아직 고르지 않은 항목 수
const remaining = computed(() => Object.values(answers.value).filter((a) => a.ok === null).length)
// 불량인데 사유를 안 쓴 항목이 있는지 (서버도 같은 규칙으로 400을 줌)
const missingNote = computed(() => Object.values(answers.value).some((a) => a.ok === false && !a.note.trim()))
// 저장할 수 있는지: 모두 골랐고, 불량에 사유가 있고, 이번 기간에 안 했고, 점검 가능한 상태
const canSave = computed(
  () => form.value && remaining.value === 0 && !missingNote.value
    && !form.value.alreadyInspected && form.value.inspectable && !saving.value,
)

// 저장 → 결과 화면
async function onSave() {
  error.value = ''
  saving.value = true
  try {
    const body = []
    for (const item of form.value.template.items) {
      const a = answers.value[item.seq]
      // 불량 항목에 사진을 골랐으면 먼저 올리고 받은 ID를 붙임 (본인이 올린 사진만 붙일 수 있음)
      const uploaded = !a.ok && a.photo ? await uploadPhoto(a.photo) : null
      body.push({
        seq: item.seq,
        ok: a.ok,
        // 양호면 사유는 보내지 않음
        note: a.ok ? null : a.note.trim(),
        photoFileId: uploaded?.id ?? null,
      })
    }
    result.value = await save(props.id, form.value.template.id, body, memo.value)
  } catch (e) {
    // 예: 이 기간에는 이미 점검을 마쳤어요. (다른 사람이 먼저 저장한 경우 409)
    error.value = e.message
  } finally {
    saving.value = false
  }
}

// 결과 화면에서 보여 줄 불량 항목
const failed = computed(() => result.value?.answers.filter((a) => !a.ok) ?? [])
</script>

<template>
  <RouterLink :to="backTo" class="back">← 돌아가기</RouterLink>

  <!-- 저장 끝: 결과 -->
  <div v-if="result" class="card done">
    <h2>{{ result.result === 'PASS' ? '모두 양호' : `불량 ${failed.length}건` }}</h2>
    <p>{{ result.manageNo || result.zoneName }} {{ cycleLabel[result.cycle] }} 점검을 저장했어요 ({{ result.periodKey }}).</p>
    <template v-if="failed.length">
      <ul>
        <li v-for="a in failed" :key="a.seq">{{ a.content }}: {{ a.note }}</li>
      </ul>
      <!-- 장비는 조치 요청이 자동으로 만들어지고, 구역은 기록만 남음 -->
      <p v-if="isZone" class="error">구역 불량은 기록으로 남았어요. 원청에서 직접 정리해 주세요.</p>
      <p v-else class="error">장비는 사용 중지로 바뀌었고, 불량 항목마다 반입 회사에 조치 요청이 들어갔어요.</p>
    </template>
    <RouterLink :to="backTo" class="btn primary">확인</RouterLink>
  </div>

  <template v-else-if="form">
    <div class="title">
      <h2>{{ form.name }} · {{ cycleLabel[cycle] }} 점검</h2>
      <span class="muted">{{ form.template.name }} · {{ form.periodKey }}</span>
    </div>
    <!-- 저장할 수 없는 경우 미리 안내 (서버도 같은 이유로 409를 줌) -->
    <p v-if="form.alreadyInspected" class="error">이번 기간에는 이미 점검을 마쳤어요.</p>
    <p v-else-if="!form.inspectable" class="error">지금 장비 상태에서는 이 점검을 할 수 없어요.</p>

    <!-- 항목 하나 = 카드 하나, 양호/불량을 크게 (현장에서 장갑 끼고도 누르기 쉽게) -->
    <div v-for="item in form.template.items" :key="item.seq" class="card item">
      <div class="q"><span class="seq">{{ item.seq }}</span>{{ item.content }}</div>
      <div class="choice">
        <button type="button" class="ok" :class="{ on: answers[item.seq].ok === true }"
          @click="answers[item.seq].ok = true">양호</button>
        <button type="button" class="ng" :class="{ on: answers[item.seq].ok === false }"
          @click="answers[item.seq].ok = false">불량</button>
      </div>
      <!-- 불량을 고르면 사유 입력칸 -->
      <textarea v-if="answers[item.seq].ok === false" v-model="answers[item.seq].note" maxlength="200"
        placeholder="불량 사유 (필수)" rows="2"></textarea>
      <!-- 불량 사진 (선택, 휴대폰이면 카메라가 바로 열림) -->
      <input v-if="answers[item.seq].ok === false" type="file" accept="image/*" capture="environment"
        @change="answers[item.seq].photo = $event.target.files[0] ?? null" />
    </div>

    <label class="memo">메모 (선택)
      <textarea v-model="memo" maxlength="500" rows="2"></textarea>
    </label>

    <p v-if="error" class="error">{{ error }}</p>
    <!-- 화면 아래 고정 저장 버튼 -->
    <div class="savebar">
      <span class="muted">
        <template v-if="remaining">{{ remaining }}개 항목 남음</template>
        <template v-else-if="missingNote">불량 사유를 적어 주세요</template>
        <template v-else>저장할 수 있어요</template>
      </span>
      <button class="btn primary" :disabled="!canSave" @click="onSave">{{ saving ? '저장 중…' : '저장' }}</button>
    </div>
  </template>

  <p v-else-if="error" class="error">{{ error }}</p>
  <p v-else class="muted">불러오는 중…</p>
</template>

<style scoped>
.title { margin: 8px 0 12px; }
.title h2 { margin: 0 0 4px; }
.item { display: grid; gap: 10px; margin-bottom: 10px; }
.q { font-size: 16px; }
.seq { display: inline-block; width: 24px; color: var(--muted); }
.choice { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.choice button { padding: 14px; border: 2px solid var(--line); border-radius: 8px; background: #fff; font-size: 16px; }
.choice .ok.on { border-color: var(--primary); background: #e6f4ea; color: var(--primary); font-weight: 700; }
.choice .ng.on { border-color: var(--danger); background: #fde8e8; color: var(--danger); font-weight: 700; }
textarea { width: 100%; padding: 10px; border: 1px solid var(--line); border-radius: 6px; font: inherit; }
.memo { display: grid; gap: 4px; margin: 6px 0 90px; font-size: 14px; }
.savebar {
  position: fixed; left: 0; right: 0; bottom: 0; display: flex; justify-content: space-between; align-items: center;
  padding: 12px 20px; background: #fff; border-top: 1px solid var(--line);
}
.savebar .btn { padding: 12px 28px; font-size: 16px; }
.done { display: grid; gap: 8px; margin-top: 8px; }
.done h2 { margin: 0; }
.done .btn { text-align: center; text-decoration: none; }
</style>
