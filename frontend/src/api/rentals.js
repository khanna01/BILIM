// 대여 API. 화면은 이 파일의 함수만 부른다.
//
// ★ 지금은 모두 예시 데이터를 돌려준다(src/examples/rentals.js). 실제 서버에는 아무것도 저장되지 않는다.
// TODO(#24): 함수마다 return 줄을 바로 위 「연결」 주석의 코드로 바꾸면 화면은 고치지 않아도 된다.
//   주석의 http와 toPage는 이렇게 가져온다.
//     import { http } from './http'
//     import { toPage } from './page'
//   다섯 함수를 함께 바꾸고 USES_EXAMPLE_RENTALS를 false로 한 뒤 src/examples/ 를 지운다.
//   일부만 바꾸면 실제로 대여했는데 내 대여에는 예시 목록이 나온다.
import * as example from '@/examples/rentals'

// true인 동안 대여 화면 위에 안내가 보이고, 배포한 화면에서는 대여와 반납 신청이 막힌다.
export const USES_EXAMPLE_RENTALS = true

// 예시 데이터로 대여하면 서버에 기록이 없는데 회원은 빌린 줄 알고 물품을 가져갈 수 있다.
// 그래서 개발 서버(npm run dev)에서만 눌러 볼 수 있게 한다. 위 값을 false로 하면 항상 풀린다.
export const CAN_REQUEST_RENTAL = !USES_EXAMPLE_RENTALS || import.meta.env.DEV

// 즉시 대여. 응답 본문은 없다.
export async function createRental({ itemId, rentalDays }) {
  // 연결: await http.post('/rentals', { itemId, rentalDays })
  return example.createRental({ itemId, rentalDays })
}

// 내 대여 목록. progress는 UNRETURNED(현재 대여) 또는 RETURNED(반납 완료).
// 받는 모양: { items: [{ rentalId, itemId, itemName, managementCode, rentedAt, dueAt, returnedAt,
//   returnPending, overdue }], page, size, total }. 관리자 대여 목록(ADMIN.md)과 같은 이름이다.
export async function fetchMyRentals({ progress, page, size = 10 }) {
  // 연결(API 만들기 전, 경로는 제안):
  //   const { data } = await http.get('/rentals', { params: { progress, page, size } })
  //   return toPage(data)
  return example.fetchMyRentals({ progress, page, size })
}

// 내 대여 건수 { unreturnedCount, returnPendingCount, overdueCount }. 서로 겹칠 수 있어 더하지 않는다.
export async function fetchMyRentalSummary() {
  // 연결(API 만들기 전, 경로는 제안): const { data } = await http.get('/rentals/summary'); return data
  return example.fetchMyRentalSummary()
}

// 대여 상세. 받는 모양은 docs/api/RENTAL.md의 「대여 상세」와 같다.
export async function fetchRental(rentalId) {
  // 연결: const { data } = await http.get(`/rentals/${rentalId}`); return data
  return example.fetchRental(rentalId)
}

// 반납 신청
export async function requestReturn(rentalId, { memberMessage }) {
  // 연결: await http.post(`/rentals/${rentalId}/return-requests`, { memberMessage })
  return example.requestReturn(rentalId, { memberMessage })
}
