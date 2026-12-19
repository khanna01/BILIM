// 회원에게 보이는 물품 상태. 분실·폐기는 서버가 숨긴다.
export const MEMBER_ITEM_STATUSES = ['AVAILABLE', 'RENTED', 'REPAIR']

// 서버 상태 값 → 화면 문구와 배지 색. 문구를 바꿀 때는 이 파일만 고친다.
export const STATUS = {
  item: {
    AVAILABLE: { label: '대여 가능', tone: 'green' },
    RENTED: { label: '대여 중', tone: 'blue' },
    REPAIR: { label: '수리 중', tone: 'orange' },
    LOST: { label: '분실', tone: 'red' },
    DISPOSED: { label: '폐기', tone: 'gray' },
  },
  // 대여 상태는 서버 값이 아니라 반납 시각·신청·기한으로 화면에서 정한다.
  rental: {
    RENTED: { label: '대여 중', tone: 'blue' },
    RETURN_PENDING: { label: '반납 대기', tone: 'orange' },
    OVERDUE: { label: '연체', tone: 'red' },
    RETURNED: { label: '반납 완료', tone: 'green' },
    RETURNED_LATE: { label: '지연 반납', tone: 'orange' },
  },
  returnRequest: {
    PENDING: { label: '대기', tone: 'orange' },
    COMPLETED: { label: '완료', tone: 'green' },
    REJECTED: { label: '반려', tone: 'red' },
    CANCELLED: { label: '취소', tone: 'gray' },
  },
  member: {
    ACTIVE: { label: '정상', tone: 'green' },
    SUSPENDED: { label: '이용 정지', tone: 'red' },
    WITHDRAWN: { label: '탈퇴', tone: 'gray' },
  },
}
