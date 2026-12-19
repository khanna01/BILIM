// 초과 시간(분) → '2일 3시간', '45분'. 큰 단위 두 개까지만 보여 준다.
export function formatMinutes(minutes) {
  if (minutes < 1) return '1분 미만'
  const days = Math.floor(minutes / 1440)
  const hours = Math.floor((minutes % 1440) / 60)
  const rest = minutes % 60
  const parts = days
    ? [`${days}일`, hours && `${hours}시간`]
    : [hours && `${hours}시간`, rest && `${rest}분`]
  return parts.filter(Boolean).join(' ')
}
