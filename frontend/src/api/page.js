// 목록 응답을 { items, page, size, total } 한 모양으로 맞춘다.
// 목록 API는 페이지 응답(C17 제안)을 준다. 아직 없는 내 대여 목록 API가 배열로 올 수도 있어 둘 다 받는다.
export function toPage(data) {
  if (Array.isArray(data)) {
    return { items: data, page: 1, size: data.length, total: data.length }
  }
  return data
}
