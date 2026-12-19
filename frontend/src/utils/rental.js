import { parseUtc } from './datetime'

// 대여 상세 응답에는 반납 대기·연체 여부가 없어 신청 이력과 기한으로 계산한다.
// 기한 안에 낸 신청이 대기 중이면 관리자 확인이 늦어져도 연체가 아니다(docs/database/TRANSACTIONS.md).
export function withProgress(rental) {
  const pending = rental.returnHistory.find((request) => request.status === 'PENDING')
  const comparedAt = pending ? parseUtc(pending.requestedAt) : new Date()
  return {
    ...rental,
    returnPending: Boolean(pending),
    overdue: !rental.returnedAt && comparedAt > parseUtc(rental.dueAt),
  }
}

// 대여 하나에 붙일 배지 값들(STATUS.rental의 키). 연체는 대여 중·반납 대기와 함께 보인다.
export function rentalBadges({ returnedAt, returnPending, overdue }) {
  if (returnedAt) return ['RETURNED']
  const progress = returnPending ? 'RETURN_PENDING' : 'RENTED'
  return overdue ? [progress, 'OVERDUE'] : [progress]
}
