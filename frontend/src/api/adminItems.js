import { http } from './http'

// 사진은 최대 26MB를 올릴 수 있고 AI 답은 서버가 35초까지 기다리므로 기본 제한(10초)보다 길게 둔다.
const FILE_TIMEOUT = 60000

// 전체 상태의 물품 목록을 이름·관리번호로 찾는다(ADM-02).
export async function fetchAdminItems({ keyword, status, page = 1, size = 20 }) {
  const params = { keyword: keyword || undefined, status: status || undefined, page, size }
  const { data } = await http.get('/admin/items', { params })
  return Array.isArray(data) ? searchInBrowser(data, params) : data
}

// 지금 서버는 전체를 배열로 주고 이름만 검색한다. 관리번호도 찾도록 전체를 받아 화면에서 거른다.
// TODO(#25): 관리자 물품 목록이 페이지 응답과 관리번호 검색을 지원하면 이 함수를 지운다.
async function searchInBrowser(items, { keyword, status, page, size }) {
  let found = items
  if (keyword) {
    const { data } = await http.get('/admin/items', { params: { status } })
    const word = keyword.toLowerCase()
    found = data.filter((item) =>
      [item.name, item.managementCode].some((text) => text.toLowerCase().includes(word)),
    )
  }
  return { items: found.slice((page - 1) * size, page * size), page, size, total: found.length }
}

export async function fetchAdminItem(id) {
  const { data } = await http.get(`/admin/items/${id}`)
  return data
}

export async function createItem({ name, categoryName, description, managementCode, status }) {
  const { data } = await http.post('/admin/items', {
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

// 수리·분실 처리와 해제. status는 AVAILABLE | REPAIR | LOST
export async function changeItemStatus(id, { status, reason }) {
  const { data } = await http.patch(`/admin/items/${id}/status`, { status, reason })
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
