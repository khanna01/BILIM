import { ref } from 'vue'
import { toApiError } from '@/api/errors'

// API 호출 하나의 로딩·오류·결과를 묶는다. 화면은 AsyncState 부품에 그대로 넘긴다.
//   const { data, loading, error, run } = useAsync(fetchItems)
//   run({ keyword: '카메라' })
export function useAsync(request) {
  const data = ref(null)
  const error = ref(null)
  const loading = ref(false)
  let latestCall = 0

  async function run(...args) {
    const call = ++latestCall
    loading.value = true
    error.value = null
    try {
      const result = await request(...args)
      // 검색을 빠르게 두 번 하면 앞 응답이 늦게 올 수 있다. 마지막 호출의 결과만 쓴다.
      if (call === latestCall) data.value = result
    } catch (cause) {
      if (call === latestCall) error.value = toApiError(cause)
    } finally {
      if (call === latestCall) loading.value = false
    }
  }

  return { data, error, loading, run }
}
