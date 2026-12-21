// 대여 하나에 붙일 배지 값들(STATUS.rental의 키). 연체는 대여 중·반납 대기와 함께 보인다.
export function rentalBadges({ returnedAt, returnPending, overdue, returnedLate }) {
  if (returnedAt) return returnedLate ? ['RETURNED', 'RETURNED_LATE'] : ['RETURNED']
  const progress = returnPending ? 'RETURN_PENDING' : 'RENTED'
  return overdue ? [progress, 'OVERDUE'] : [progress]
}
