import { http } from './http'

export async function createRental({ itemId, rentalDays }) {
  const { data } = await http.post('/rentals', { itemId, rentalDays })
  return data
}

export async function fetchMyRentals({ progress, page, size = 10 }) {
  const { data } = await http.get('/rentals', { params: { progress, page, size } })
  return data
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
