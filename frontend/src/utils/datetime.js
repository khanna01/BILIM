import { locale } from '@/i18n'

// 서버는 시각을 오프셋 없는 UTC(2026-12-18T08:50:00)로 준다.
// 그대로 new Date()에 넣으면 한국 시각으로 잘못 읽히므로 끝에 Z를 붙여 UTC임을 알린다.
export function parseUtc(value) {
  return value ? new Date(`${value.slice(0, 19)}Z`) : null
}

// 물품을 빌리고 돌려주는 곳이 한국이므로 어느 언어에서든 한국 시각으로 보여 준다.
function format(value, timeStyle) {
  const date = value instanceof Date ? value : parseUtc(value)
  if (!date) return '-'
  // 한국어는 '2026.12.18 17:50'으로 쓴다. sv-SE 형식이 '2026-12-18 17:50'이라 점으로만 바꾸면 된다.
  const isKorean = locale.value === 'ko'
  const text = new Intl.DateTimeFormat(isKorean ? 'sv-SE' : locale.value, {
    timeZone: 'Asia/Seoul',
    dateStyle: isKorean ? 'short' : 'medium',
    timeStyle,
  }).format(date)
  return isKorean ? text.replaceAll('-', '.') : text
}

// '2026-12-18T08:50:00' → '2026.12.18 17:50' (영어는 'Dec 18, 2026, 5:50 PM'). Date 객체도 받는다.
export function formatDateTime(value) {
  return format(value, 'short')
}

// '2026-12-18T08:50:00' → '2026.12.18' (영어는 'Dec 18, 2026')
export function formatDate(value) {
  return format(value)
}
