<script setup>
import { ref, computed, onMounted } from 'vue'
import { getTbm, addTbmAttendees } from '@/api/tbm'
import { auth } from '@/stores/auth'
import { formatTime, todayString } from '@/utils/labels'

// 주소의 :id
const props = defineProps({ id: String })
const tbm = ref(null)
// 늦게 온 참석자 입력
const late = ref({ name: '', companyName: auth.user.companyName })
const error = ref('')

async function load() {
  tbm.value = await getTbm(props.id)
}
onMounted(() => load().catch((e) => (error.value = e.message)))

// 작업 당일에만 추가 가능 (작성자인지는 서버가 확인해서 아니면 403 문구가 나옴)
const isToday = computed(() => tbm.value?.workDate === todayString())

// 늦게 온 참석자 추가 → 다시 불러오기
async function onAdd() {
  error.value = ''
  try {
    await addTbmAttendees(props.id, [{ name: late.value.name.trim(), companyName: late.value.companyName.trim() }])
    late.value.name = ''
    await load()
  } catch (e) {
    error.value = e.message
  }
}
</script>

<template>
  <RouterLink to="/tbm" class="back">← TBM 목록</RouterLink>
  <p v-if="error && !tbm" class="error">{{ error }}</p>

  <template v-if="tbm">
    <div class="card info">
      <h2>{{ tbm.workContent }}</h2>
      <div class="muted">{{ tbm.workDate }} · {{ tbm.siteName }}{{ tbm.zoneName ? ' · ' + tbm.zoneName : '' }}</div>
      <div class="muted">{{ tbm.companyName }} · 진행 {{ tbm.leaderName }}</div>
      <div class="box"><span class="muted">위험 요인과 대책</span><div class="pre">{{ tbm.hazards }}</div></div>
      <img v-if="tbm.photoUrl" :src="tbm.photoUrl" alt="TBM 사진" />
    </div>

    <h3>참석자 {{ tbm.attendees.length }}명</h3>
    <table class="card">
      <thead><tr><th>이름</th><th>소속</th><th>확인 시각</th></tr></thead>
      <tbody>
        <tr v-for="(a, i) in tbm.attendees" :key="i">
          <td>{{ a.name }}</td><td>{{ a.companyName }}</td><td>{{ formatTime(a.checkedAt) }}</td>
        </tr>
      </tbody>
    </table>

    <!-- 늦게 온 사람: 당일만 (지난 TBM은 서버가 409로 막음) -->
    <form v-if="isToday" class="card late" @submit.prevent="onAdd">
      <strong>늦게 온 참석자 추가</strong>
      <div class="attendee">
        <input v-model="late.name" maxlength="30" placeholder="이름" required />
        <input v-model="late.companyName" maxlength="100" placeholder="소속" required />
        <button class="btn primary">추가</button>
      </div>
      <p v-if="error" class="error">{{ error }}</p>
    </form>
    <p v-else class="muted">작업일이 지난 TBM은 고칠 수 없어요.</p>
  </template>
</template>

<style scoped>
.info { display: grid; gap: 6px; margin-top: 8px; }
h2 { margin: 0; }
h3 { margin: 20px 0 8px; }
.box { background: var(--bg); padding: 8px 10px; border-radius: 10px; }
.pre { white-space: pre-line; }
img { max-width: 100%; max-height: 260px; border-radius: 10px; object-fit: contain; }
.late { display: grid; gap: 8px; margin-top: 12px; }
.attendee { display: grid; grid-template-columns: 1fr 1fr auto; gap: 6px; }
.attendee input { padding: 8px; border: 1px solid var(--line); border-radius: 10px; }
</style>
