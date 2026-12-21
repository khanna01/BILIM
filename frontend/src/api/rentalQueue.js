import { syncServerClock } from '@/utils/serverClock'
import { http } from './http'
import { fetchMyRentals } from './rentals'

// 시각 오픈 물품의 선착순 신청(docs/api/RENTAL_QUEUE.md). 두 함수 모두 접수 하나를 돌려준다.
//   { queueId, itemId, status: WAITING | SUCCEEDED | FAILED, resultCode, rentalId, waitingAhead,
//     requestedAt, processedAt }

// 응답의 Date 헤더로 서버 시계를 함께 맞춘다. 거절된 응답에도 헤더가 있다.
async function send(request) {
  const sentAt = Date.now()
  const sync = (response) => syncServerClock(response?.headers.date, sentAt, Date.now())
  try {
    const response = await request()
    sync(response)
    return response.data
  } catch (error) {
    sync(error.response)
    throw error
  }
}

// 신청. 이미 기다리는 중이면 서버가 새로 만들지 않고 기존 접수를 돌려준다.
export function applyToQueue({ itemId, rentalDays }) {
  return send(() => http.post('/rentals/queue', { itemId, rentalDays }))
}

// 이 물품에 낸 내 가장 최근 접수. 신청한 적이 없으면 null
export async function fetchMyQueueEntry(itemId) {
  try {
    return await send(() => http.get('/rentals/queue', { params: { itemId } }))
  } catch (error) {
    if (error.response?.data?.code === 'QUEUE_ENTRY_NOT_FOUND') return null
    throw error
  }
}

// 미반납 일반 대여도 있으므로 현재 회원의 성공 접수와 대여 번호가 같은지 확인한다.
// 한 번에 최대 세 물품만 확인하고, 반납 신청 후 실제 확인 전까지도 제한을 유지한다.
export async function hasQueuedRental(currentItemId, rentalTypes, stale) {
  let lastPage = 1
  for (let page = 1; page <= lastPage && !stale(); page++) {
    const { items, total, size } = await fetchMyRentals({ progress: 'UNRETURNED', page })
    if (stale()) return false
    const candidates = items.filter(row => !row.returnedAt && row.itemId !== currentItemId)
    for (let i = 0; i < candidates.length; i += 3) {
      if (stale()) return false
      const matches = await Promise.all(candidates.slice(i, i + 3).map(async row => {
        // 같은 대여 번호는 생성 경로가 바뀌지 않는다. 다음 주기에는 목록만 갱신한다.
        if (!rentalTypes.has(row.rentalId)) {
          const entry = await fetchMyQueueEntry(row.itemId)
          rentalTypes.set(row.rentalId, entry?.status === 'SUCCEEDED' && entry.rentalId === row.rentalId)
        }
        return rentalTypes.get(row.rentalId)
      }))
      if (matches.some(Boolean)) return true
    }
    if (!items.length || !size) break
    if (page === 1) lastPage = Math.ceil(total / size)
  }
  return false
}
