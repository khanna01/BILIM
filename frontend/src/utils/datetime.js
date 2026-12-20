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

// datetime-local 입력칸에 넣고 빼는 한국 시각. 입력칸은 시간대를 모르므로 기기의 시간대와 상관없이 한국 시각으로 다룬다.
const KOREA_OFFSET = 9 * 60 * 60 * 1000

// '2026-12-24T01:30:00' → '2026-12-24T10:30'
export function toKoreanInput(value) {
  const date = parseUtc(value)
  return date ? new Date(date.getTime() + KOREA_OFFSET).toISOString().slice(0, 16) : ''
}

// '2026-12-24T10:30' → 한국 시각 10시 30분의 Date. 빈 값이면 Invalid Date
export function fromKoreanInput(text) {
  return new Date(`${text}:00+09:00`)
}
