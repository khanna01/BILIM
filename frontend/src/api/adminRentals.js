import { t } from '@/i18n'
import { http } from './http'
import { toPage } from './page'

// 관리 현황 숫자 { returnPendingCount, overdueRentalCount, overdueMemberCount, overduePendingCount, itemCounts }
export async function fetchDashboard() {
  const { data } = await http.get('/admin/dashboard')
  return data
}

// 전체 대여 목록. progress는 UNRETURNED(미반납) | RETURNED(반납 완료), 비우면 전체
export async function fetchAdminRentals({ keyword, progress, itemId, memberId, page = 1, size = 20 }) {
  const { data } = await http.get('/admin/rentals', {
    params: {
      keyword: keyword || undefined,
      progress: progress || undefined,
      itemId,
      memberId,
      page,
      size,
    },
  })
  return toPage(data)
}

// 대여 상세. 상세 API에는 회원 이름과 연체·지연 반납 여부가 없어 목록 API의 같은 대여에서 가져온다.
// 연체를 화면에서 따로 계산하면 서버와 기준이 어긋날 수 있다.
export async function fetchAdminRental(id) {
  const { data } = await http.get(`/admin/rentals/${id}`)
  const { memberId, rental, adminNotes } = data
  const { items } = await fetchAdminRentals({ memberId, itemId: rental.itemId, size: 100 })
  const summary = items.find((item) => item.rentalId === rental.rentalId)
  const memberName = summary?.memberName ?? t('adminRental.unknownMember', { id: memberId })
  const pending = rental.returnHistory.find((request) => request.status === 'PENDING')
  return {
    ...rental,
    memberId,
    memberName,
    overdue: summary?.overdue ?? false,
    returnedLate: summary?.returnedLate ?? false,
    returnPending: Boolean(pending),
    // 반납 확인 창(ReturnConfirmModal)에 그대로 넘길 수 있는 신청 정보
    pendingRequest: pending ? { ...rental, ...pending, memberName } : null,
    adminNotes,
  }
}

export async function fetchReturnRequests({ status = 'PENDING', page = 1, size = 20 }) {
  const { data } = await http.get('/admin/return-requests', { params: { status, page, size } })
  return toPage(data)
}

// 실물을 확인한 뒤 반납을 완료한다. itemStatus는 AVAILABLE(정상) | REPAIR(이상 있음)
// reason은 물품 상태 이력에, adminNote는 관리자만 보는 대여 메모에 남는다.
// 서버에 저장하는 기록이라 화면 언어와 관계없이 한국어로 보낸다.
export async function completeReturn(requestId, { itemStatus, memo }) {
  const { data } = await http.patch(`/admin/return-requests/${requestId}/complete`, {
    itemStatus,
    reason: memo || '정상 회수',
    adminNote: memo || null,
  })
  return data
}

// 연체 목록의 행은 모두 연체 중인 미반납 대여다. 대여 목록과 같은 표에 넣을 수 있게 표시를 더한다.
export async function fetchOverdueRentals({ page = 1, size = 20 }) {
  const { data } = await http.get('/admin/overdue-rentals', { params: { page, size } })
  const result = toPage(data)
  return { ...result, items: result.items.map((row) => ({ ...row, overdue: true, returnedAt: null })) }
}

export async function fetchOverdueMembers({ page = 1, size = 20 }) {
  const { data } = await http.get('/admin/overdue-members', { params: { page, size } })
  return toPage(data)
}

export async function fetchAttentionSummary() {
  const { data } = await http.get('/admin/rental-attention/summary')
  return data
}

export async function fetchAttentionPage({ type, page, size = 20 }) {
  // 조회 도중 새 회차가 완료되면 두 응답을 한 번만 다시 맞춘다.
  for (let attempt = 0; attempt < 2; attempt++) {
    const [summary, { data }] = await Promise.all([
      fetchAttentionSummary(),
      http.get('/admin/rental-attention', { params: { type: type || undefined, page, size } }),
    ])
    if (summary.snapshotAt === data.snapshotAt) return { summary, ...data }
  }
  throw Object.assign(new Error(t('attention.changed')), { isApiError: true })
}
