<script setup>
// 안전일지 로고: 갈색 둥근 사각형 + 점검표·체크 아이콘 (size: 한 변 픽셀)
defineProps({ size: { type: Number, default: 28 } })
</script>

<template>
  <span class="logo-mark" :style="{ width: size + 'px', height: size + 'px', borderRadius: size * 0.28 + 'px' }">
    <!-- 점검표(클립보드) 아이콘 선만 그림 (Tabler Icons clipboard-check, MIT) -->
    <svg :width="size * 0.66" :height="size * 0.66" viewBox="0 0 24 24" fill="none" stroke="currentColor"
      stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
      <!-- 판 -->
      <path d="M9 5h-2a2 2 0 0 0 -2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2 -2v-12a2 2 0 0 0 -2 -2h-2" />
      <!-- 위쪽 집게 -->
      <path d="M9 5a2 2 0 0 1 2 -2h2a2 2 0 0 1 2 2a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2z" />
      <!-- 체크 표시 -->
      <path d="M9 14l2 2l4 -4" />
    </svg>
  </span>
</template>

<style scoped>
.logo-mark { display: inline-grid; place-items: center; background: var(--primary); color: #fff; flex: none; }
</style>
