import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// Vite 설정
export default defineConfig({
  // .vue 파일을 읽을 수 있게 하는 플러그인
  plugins: [vue()],
  resolve: {
    alias: {
      // import 할 때 '@'를 src 폴더로 (예: '@/api/client')
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    // 화면 주소 (백엔드 CORS·QR 주소 기본값과 같은 5173)
    port: 5173,
    proxy: {
      // 화면에서 /api 로 부르면 Vite가 백엔드(8080)로 넘겨 줌
      // → 브라우저 입장에서는 같은 주소라 CORS가 필요 없고, 리프레시 토큰 쿠키(SameSite=Strict)도 그대로 전달됨
      '/api': 'http://localhost:8080',
    },
  },
})
