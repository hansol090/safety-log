import { reactive } from 'vue'
import { getNotifications } from '@/api/notifications'

// 안 읽은 알림 수 (머리글과 알림 화면이 같이 씀: 알림 화면에서 읽으면 머리글 숫자도 바로 줄어듦)
export const notice = reactive({
  unread: 0,

  // 서버에서 다시 세기 (실패해도 화면은 그대로 사용)
  async refresh() {
    try {
      this.unread = (await getNotifications()).unreadCount
    } catch {
      this.unread = 0
    }
  },
})
