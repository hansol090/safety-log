import { api } from './client'

// 사진 올리기 → { id, url } (id를 점검 항목·조치에 photoFileId로 붙임)
export function uploadPhoto(file) {
  const form = new FormData()
  // 서버가 받는 필드 이름은 file
  form.append('file', file)
  return api('/files', { method: 'POST', body: form })
}
