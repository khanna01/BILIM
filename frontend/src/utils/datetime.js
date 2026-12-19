// 서버는 시각을 오프셋 없는 UTC(2026-12-18T08:50:00)로 준다.
// 그대로 new Date()에 넣으면 한국 시각으로 잘못 읽히므로 끝에 Z를 붙여 UTC임을 알린다.
export function parseUtc(value) {
  return value ? new Date(`${value.slice(0, 19)}Z`) : null
}

// sv-SE 형식은 '2026-12-18 17:50' 처럼 나와 점으로만 바꾸면 된다.
const kstFormat = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Seoul',
  dateStyle: 'short',
  timeStyle: 'short',
})

// '2026-12-18T08:50:00' → '2026.12.18 17:50'. Date 객체도 받는다.
export function formatDateTime(value) {
  const date = value instanceof Date ? value : parseUtc(value)
  return date ? kstFormat.format(date).replaceAll('-', '.') : '-'
}

// '2026-12-18T08:50:00' → '2026.12.18'
export function formatDate(value) {
  return formatDateTime(value).split(' ')[0]
}
