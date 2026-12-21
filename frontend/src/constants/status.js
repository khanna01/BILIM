import { t } from '@/i18n'

// 회원에게 보이는 물품 상태. 분실·폐기는 서버가 숨긴다.
export const MEMBER_ITEM_STATUSES = ['AVAILABLE', 'RENTED', 'REPAIR']

// label은 읽을 때마다 지금 화면 언어의 문구(src/locales/의 status)를 찾는다.
// <script>에서 변수에 담아 두면 그때 언어로 굳으므로 computed 안에서 읽는다.
const status = (key, tone) => ({
  tone,
  get label() {
    return t(`status.${key}`)
  },
})

// 서버 상태 값 → 화면 문구와 배지 색
export const STATUS = {
  item: {
    AVAILABLE: status('item.AVAILABLE', 'green'),
    RENTED: status('item.RENTED', 'blue'),
    REPAIR: status('item.REPAIR', 'orange'),
    LOST: status('item.LOST', 'red'),
    DISPOSED: status('item.DISPOSED', 'gray'),
  },
  // 대여 상태는 서버 값이 아니라 반납 시각·신청·기한으로 화면에서 정한다.
  rental: {
    RENTED: status('rental.RENTED', 'blue'),
    RETURN_PENDING: status('rental.RETURN_PENDING', 'orange'),
    DUE_SOON: status('rental.DUE_SOON', 'orange'),
    OVERDUE: status('rental.OVERDUE', 'red'),
    RETURNED: status('rental.RETURNED', 'green'),
    RETURNED_LATE: status('rental.RETURNED_LATE', 'orange'),
  },
  returnRequest: {
    PENDING: status('returnRequest.PENDING', 'orange'),
    COMPLETED: status('returnRequest.COMPLETED', 'green'),
    REJECTED: status('returnRequest.REJECTED', 'red'),
    CANCELLED: status('returnRequest.CANCELLED', 'gray'),
  },
  member: {
    ACTIVE: status('member.ACTIVE', 'green'),
    SUSPENDED: status('member.SUSPENDED', 'red'),
    WITHDRAWN: status('member.WITHDRAWN', 'gray'),
  },
}
