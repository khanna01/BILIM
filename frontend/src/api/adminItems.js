import { http } from './http'
import { toPage } from './page'

// 사진은 한 번에 90MB까지 올리고 AI 답은 서버가 35초까지 기다리므로 기본 제한(10초)보다 길게 둔다.
// 3분이면 업로드가 느린 곳(초당 5Mb)에서도 90MB를 보낼 수 있다.
const FILE_TIMEOUT = 180000

// 전체 상태의 물품 목록을 이름·관리번호로 찾는다(ADM-02).
export async function fetchAdminItems({ keyword, status, page = 1, size = 20 }) {
  const { data } = await http.get('/admin/items', {
    params: { keyword: keyword || undefined, status: status || undefined, page, size },
  })
  return toPage(data)
}

export async function fetchAdminItem(id) {
  const { data } = await http.get(`/admin/items/${id}`)
  return data
}

export async function fetchItemStatusHistory({ id, page, size }) {
  const { data } = await http.get(`/admin/items/${id}/status-history`, { params: { page, size } })
  return toPage(data)
}

export async function createItem({ sourceLocale, name, categoryName, description, managementCode, status }) {
  const { data } = await http.post('/admin/items', {
    sourceLocale,
    name,
    categoryName,
    description,
    managementCode,
    status,
  })
  return data
}

// 보내지 않은 값은 서버에서 비워지므로 세 값을 항상 함께 보낸다.
export async function updateItem(id, { name, categoryName, description }) {
  const { data } = await http.put(`/admin/items/${id}`, { name, categoryName, description })
  return data
}

// 수리·분실 처리와 해제. status는 AVAILABLE | REPAIR | LOST | RENTED(대여 중 분실품을 되찾음)
// rentalId는 화면에서 본 미반납 대여. 그 사이 대여가 바뀌었으면 서버가 거절한다.
export async function changeItemStatus(id, { status, reason, rentalId }) {
  const { data } = await http.patch(`/admin/items/${id}/status`, { status, reason, rentalId })
  return data
}

// 시각 오픈(선착순 대여) 지정·변경. date는 Date 객체이고 UTC로 바꿔 보낸다.
export async function changeOpenTime(id, date) {
  const { data } = await http.put(`/admin/items/${id}/available-from`, {
    availableFrom: date.toISOString(),
  })
  return data
}

// 시각 오픈 해제. 바로 빌릴 수 있는 일반 물품이 된다.
export async function clearOpenTime(id) {
  const { data } = await http.delete(`/admin/items/${id}/available-from`)
  return data
}

export async function disposeItem(id, { reason }) {
  const { data } = await http.post(`/admin/items/${id}/dispose`, { reason })
  return data
}

export async function addItemImages(id, files) {
  const form = new FormData()
  files.forEach((file) => form.append('files', file))
  const { data } = await http.post(`/admin/items/${id}/images`, form, { timeout: FILE_TIMEOUT })
  return data
}

export async function replaceItemImage(id, imageId, file) {
  const form = new FormData()
  form.append('file', file)
  const { data } = await http.put(`/admin/items/${id}/images/${imageId}`, form, {
    timeout: FILE_TIMEOUT,
  })
  return data
}

export async function deleteItemImage(id, imageId) {
  await http.delete(`/admin/items/${id}/images/${imageId}`)
}

// 사진 한 장으로 { name, categoryName, description } 초안을 받는다. 모르는 값은 null이고 저장하지 않는다.
export async function draftItem(file) {
  const form = new FormData()
  form.append('file', file)
  const { data } = await http.post('/admin/items/draft', form, { timeout: FILE_TIMEOUT })
  return data
}
