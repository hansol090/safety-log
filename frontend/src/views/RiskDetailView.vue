<script setup>
import { ref, onMounted } from 'vue'
import { getRisk } from '@/api/risk'
import { riskLevelLabel } from '@/utils/labels'

const props = defineProps({ id: String })
const risk = ref(null)
const error = ref('')

onMounted(async () => {
  try {
    risk.value = await getRisk(props.id)
  } catch (e) {
    error.value = e.message
  }
})
</script>

<template>
  <RouterLink to="/risks" class="back">← 위험성평가 목록</RouterLink>
  <p v-if="error" class="error">{{ error }}</p>

  <template v-if="risk">
    <div class="card info">
      <h2>{{ risk.title }}</h2>
      <div class="muted">{{ risk.assessedOn }} · {{ risk.siteName }}{{ risk.zoneName ? ' · ' + risk.zoneName : '' }} · {{ risk.assessorName }}</div>
    </div>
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
.table-wrap { overflow-x: auto; padding: 0; }
</style>
