import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './style.css'

// 앱 만들기 → 라우터 연결 → #app에 붙이기
createApp(App).use(router).mount('#app')
