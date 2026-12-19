import { ref } from 'vue'
import { defineStore } from 'pinia'
import { fetchReturnRequests } from '@/api/adminRentals'

// 관리자 메뉴의 「반납 신청」 옆에 보여 줄 대기 건수
export const useAdminCountsStore = defineStore('adminCounts', () => {
  const pendingReturns = ref(0)

  let latestCall = 0

  async function refresh() {
    const call = ++latestCall
    try {
      const { total } = await fetchReturnRequests({ status: 'PENDING', size: 1 })
      if (call === latestCall) pendingReturns.value = total // 늦게 온 옛 숫자로 덮지 않는다
    } catch {
      // 메뉴의 보조 숫자라 실패해도 화면을 막지 않고 이전 값을 둔다.
    }
  }

  return { pendingReturns, refresh }
})
