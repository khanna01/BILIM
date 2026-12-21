import { http } from './http'
import { toPage } from './page'

export async function createRental({ itemId, rentalDays }) {
  const { data } = await http.post('/rentals', { itemId, rentalDays })
  return data
}

export async function fetchMyRentals({ progress, page = 1, size = 10 }) {
  const { data } = await http.get('/rentals', { params: { progress, page, size } })
  return toPage(data)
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
