import { locale } from '@/i18n'
import { http } from './http'
import { toPage } from './page'

// 회원 물품 목록. 빈 조건은 보내지 않는다.
export async function fetchItems({ keyword, categoryName, status, page, sort, size = 12 }) {
  const { data } = await http.get('/items', {
    params: {
      locale: locale.value,
      keyword: keyword || undefined,
      categoryName: categoryName || undefined,
      status: status || undefined,
      sort: sort || undefined,
      page,
      size,
    },
  })
  return toPage(data)
}

export async function fetchItem(id) {
  const { data } = await http.get(`/items/${id}`, { params: { locale: locale.value } })
  return data
}
