import { syncServerClock } from '@/utils/serverClock'
import { http } from './http'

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

// 접수로 만들어진 대여가 이미 반납됐는지. 반납한 뒤에도 접수는 SUCCEEDED로 남아 대여 상세를 봐야 안다.
// rentals.js의 fetchRental은 아직 예시 데이터라 여기서 직접 부른다(#24).
export async function isRentalReturned(rentalId) {
  const { data } = await http.get(`/rentals/${rentalId}`)
  return Boolean(data.returnedAt)
}
