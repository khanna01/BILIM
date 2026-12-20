// 휴대폰 시계가 서버와 다를 때 오픈까지 남은 시간을 맞춘다.
// 응답의 Date 헤더는 초 단위라 서버 시각은 그 시각부터 1초 사이에 있고, 헤더는 보낸 시각과 받은 시각 사이에 만들어졌다.
// 여기서 나온 「서버 시각 - 휴대폰 시각」의 범위를 응답을 받을 때마다 좁혀 간다.
let min = -Infinity
let max = Infinity

export function syncServerClock(dateHeader, sentAt, receivedAt) {
  const serverDate = Date.parse(dateHeader)
  if (Number.isNaN(serverDate)) return
  const low = serverDate - receivedAt
  const high = serverDate + 1000 - sentAt
  const overlaps = low <= max && high >= min
  // 겹치지 않으면 그 사이 휴대폰 시계가 바뀐 것이므로 새 범위로 다시 시작한다.
  min = overlaps ? Math.max(min, low) : low
  max = overlaps ? Math.min(max, high) : high
}

// 서버의 지금 시각(ms). 범위에 0이 들어가면 휴대폰 시계가 맞는 것으로 보고 그대로 쓴다.
export function serverNow() {
  const isCorrect = min <= 0 && max >= 0
  return Date.now() + (isCorrect ? 0 : (min + max) / 2)
}
