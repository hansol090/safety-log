<script setup>
import { ref, onMounted } from 'vue'
import { getSites } from '@/api/dashboard'
import { getZones, getZoneForm } from '@/api/zones'
import { cycleLabel } from '@/utils/labels'

// 사업장별 구역과 주기별 점검 상태: [{ site, zones: [{ zone, forms: [{ cycle, done }] }] }]
const groups = ref([])
const error = ref('')
const loading = ref(true)

// 구역은 반입 점검이 없음
const CYCLES = ['DAILY', 'WEEKLY', 'MONTHLY']

// 구역 하나의 주기별 상태 (점검표가 없는 주기는 404라서 빼기)
async function formsOf(zoneId) {
  const results = await Promise.all(
    CYCLES.map((c) => getZoneForm(zoneId, c).then((f) => ({ cycle: c, done: f.done, periodKey: f.periodKey }))
      .catch(() => null)),
  )
  return results.filter(Boolean)
}

onMounted(async () => {
  try {
    const sites = await getSites()
    // 사업장마다 구역 목록 → 구역마다 주기별 상태 (모두 동시에 요청)
    groups.value = await Promise.all(sites.map(async (site) => {
      const zones = await getZones(site.id)
      return { site, zones: await Promise.all(zones.map(async (zone) => ({ zone, forms: await formsOf(zone.id) }))) }
    }))
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <h2>구역 점검</h2>
  <p class="muted">창고·통로 같은 구역 점검이에요. 불량이 나와도 조치 요청은 만들지 않고 기록만 남아요.</p>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="loading" class="muted">불러오는 중…</p>

  <section v-for="g in groups" :key="g.site.id">
    <h3>{{ g.site.name }}</h3>
    <p v-if="!g.zones.length" class="muted">등록된 구역이 없어요.</p>
    <div class="list">
      <div v-for="z in g.zones" :key="z.zone.id" class="card item">
        <strong>{{ z.zone.name }}</strong>
        <p v-if="!z.forms.length" class="muted small">사용 중인 구역 점검표가 없어요.</p>
        <!-- 주기마다: 완료면 표시, 아니면 점검하기 -->
        <div v-for="f in z.forms" :key="f.cycle" class="row">
          <span>{{ cycleLabel[f.cycle] }} <span class="muted small">{{ f.periodKey }}</span></span>
          <span v-if="f.done" class="badge PASS">완료</span>
          <RouterLink v-else :to="`/zones/${z.zone.id}/inspect/${f.cycle}`" class="btn primary small">점검하기</RouterLink>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
h2 { margin: 0 0 4px; }
h3 { margin: 20px 0 8px; }
.list { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 12px; }
.item { display: grid; gap: 8px; }
.row { display: flex; justify-content: space-between; align-items: center; }
.small { font-size: 13px; }
.btn.small { padding: 4px 10px; text-decoration: none; }
</style>
