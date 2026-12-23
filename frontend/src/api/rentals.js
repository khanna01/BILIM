import { locale } from '@/i18n'
import { http } from './http'
import { toPage } from './page'

export async function createRental({ itemId, rentalDays }) {
  const { data } = await http.post('/rentals', { itemId, rentalDays })
  return data
}

export async function fetchMyRentals({ progress, page = 1, size = 10 }) {
  const { data } = await http.get('/rentals', { params: { progress, page, size, locale: locale.value } })
  return toPage(data)
}

// 대여 중인 일반 물품만 확인한다. 반납 신청 후에도 관리자가 확인할 때까지는 미반납이다.
export async function findMyCurrentRental(itemId) {
  let lastPage = 1
  for (let page = 1; page <= lastPage; page++) {
    const { items, total, size } = await fetchMyRentals({ progress: 'UNRETURNED', page, size: 50 })
    const match = items.find(row => row.itemId === itemId && !row.returnedAt)
    if (match) return match
    if (!items.length || !size) break
    if (page === 1) lastPage = Math.ceil(total / size)
  }
  return null
}

export async function fetchMyRentalSummary() {
  const { data } = await http.get('/rentals/summary')
  return data
}

export async function fetchRental(rentalId) {
  const { data } = await http.get(`/rentals/${rentalId}`)
  return data
}

export async function requestReturn(rentalId, { memberMessage }) {
  const { data } = await http.post(`/rentals/${rentalId}/return-requests`, { memberMessage })
  return data
}

export async function cancelReturn(rentalId, requestId) {
  await http.patch(`/rentals/${rentalId}/return-requests/${requestId}/cancel`)
}
