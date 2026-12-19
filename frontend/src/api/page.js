// 목록 응답을 { items, page, size, total } 한 모양으로 맞춘다.
// 지금은 배열로 오는 API가 있고, 페이지 응답(C17 제안)으로 바뀔 예정이라 둘 다 받는다.
export function toPage(data) {
  if (Array.isArray(data)) {
    return { items: data, page: 1, size: data.length, total: data.length }
  }
  return data
}
