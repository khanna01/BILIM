// ★ 예시 데이터. 서버에 연결하기 전에 대여 화면을 보기 위한 것이며, 새로고침하면 처음으로 돌아간다.
// 값의 모양은 docs/api/RENTAL.md의 대여 상세 응답과 같다. 연결이 끝나면 이 폴더를 지운다.
import { fetchItem } from '@/api/items'
import { withProgress } from '@/utils/rental'

const DAY = 24 * 60 * 60 * 1000

// 서버처럼 오프셋 없는 UTC 문자열로 만든다.
const utcAfter = (days) => new Date(Date.now() + days * DAY).toISOString().slice(0, 19)

function makeRental(rentalId, itemId, itemName, managementCode, rentedDaysAgo, rentalDays) {
  return {
    rentalId,
    itemId,
    itemName,
    managementCode,
    rentalDays,
    rentedAt: utcAfter(-rentedDaysAgo),
    dueAt: utcAfter(rentalDays - rentedDaysAgo),
    returnEffectiveAt: null,
    returnedAt: null,
    returnHistory: [],
  }
}

function makeRequest(returnRequestId, memberMessage, requestedDaysAgo) {
  return {
    returnRequestId,
    status: 'PENDING',
    memberMessage,
    requestedAt: utcAfter(-requestedDaysAgo),
    resolvedAt: null,
    publicReason: null,
  }
}

// 실제 물품과 겹치지 않도록 물품 번호는 9000번대를 쓴다.
const overdue = makeRental(104, 9002, '업무용 노트북', 'NB-002', 5, 3)
const pending = makeRental(103, 9003, '알루미늄 삼각대', 'TRI-003', 2, 3)
pending.returnHistory = [makeRequest(22, '구성품을 모두 넣었습니다.', 0.1)]
const returned = makeRental(101, 9004, '휴대용 프로젝터', 'PJ-004', 12, 2)
const completed = { ...makeRequest(21, null, 10.5), status: 'COMPLETED', resolvedAt: utcAfter(-10) }
returned.returnHistory = [completed]
returned.returnEffectiveAt = completed.requestedAt
returned.returnedAt = completed.resolvedAt

let rentals = [overdue, pending, returned]
let nextId = 105

// 실제 요청처럼 조금 기다려 로딩 화면이 보이게 한다.
const respond = (value) =>
  new Promise((resolve) => setTimeout(() => resolve(structuredClone(value)), 300))

// 서버 오류와 같은 모양(api/errors.js)
const fail = (status, code, message) =>
  Promise.reject({ isApiError: true, status, code, message })

const find = (rentalId) => rentals.find((rental) => rental.rentalId === Number(rentalId))

export async function createRental({ itemId, rentalDays }) {
  const item = await fetchItem(itemId)
  if (rentals.some((rental) => rental.itemId === item.id && !rental.returnedAt)) {
    return fail(409, 'ACTIVE_RENTAL_EXISTS', '이미 대여 중인 물품입니다.')
  }
  rentals = [
    makeRental(nextId++, item.id, item.name, item.managementCode, 0, rentalDays),
    ...rentals,
  ]
  return respond(undefined)
}

export function fetchMyRentals({ progress, page, size }) {
  const matched = rentals
    .filter((rental) => (progress === 'RETURNED' ? rental.returnedAt : !rental.returnedAt))
    .map(withProgress)
  return respond({
    items: matched.slice((page - 1) * size, page * size),
    page,
    size,
    total: matched.length,
  })
}

export function fetchMyRentalSummary() {
  const unreturned = rentals.filter((rental) => !rental.returnedAt).map(withProgress)
  return respond({
    unreturnedCount: unreturned.length,
    returnPendingCount: unreturned.filter((rental) => rental.returnPending).length,
    overdueCount: unreturned.filter((rental) => rental.overdue).length,
  })
}

const notFound = () => fail(404, 'RENTAL_NOT_FOUND', '대여를 찾을 수 없습니다.')

export function fetchRental(rentalId) {
  const rental = find(rentalId)
  return rental ? respond(rental) : notFound()
}

export function requestReturn(rentalId, { memberMessage }) {
  const rental = find(rentalId)
  if (!rental) return notFound()
  if (withProgress(rental).returnPending) {
    return fail(409, 'RETURN_PENDING', '이미 반납 신청이 대기 중입니다.')
  }
  rental.returnHistory.push(makeRequest(nextId++, memberMessage || null, 0))
  return respond(undefined)
}
