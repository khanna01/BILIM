# 시각 오픈 대기열 API

정해진 시각에 대여가 열리는 물품을 선착순으로 빌려주는 API입니다(RNT-09). 물품 하나는 한 명만 빌립니다. 쿠폰 3장을 나눠 주려면 물품을 3개 등록합니다.

누른 순간 바로 빌려주지 않고 **접수**와 **처리**를 나눕니다. 요청은 먼저 대기열에 줄을 서고, 서버 작업자는 맨 앞부터 처리하고 한 번의 실행이 끝난 뒤 기본 200ms를 기다렸다가 다음 작업을 확인합니다(`fixedDelay`). 그래서 화면은 접수한 뒤 결과를 한 번 더 물어봐야 합니다.

| 권한 | 요청 | 설명 | 성공 |
|---|---|---|---|
| 관리자 | `PUT /api/v1/admin/items/{id}/available-from` | 오픈 시각 지정·변경 | 200 |
| 관리자 | `DELETE /api/v1/admin/items/{id}/available-from` | 오픈 시각 해제. 일반 물품으로 되돌림 | 200 |
| 회원 | `POST /api/v1/rentals/queue` | 대기열 접수 | 202 |
| 회원 | `GET /api/v1/rentals/queue?itemId={id}` | 그 물품에 대한 내 가장 최근 접수 | 200 |

모든 요청에 `Authorization: Bearer <accessToken>`이 필요합니다([토큰 전달](AUTH.md)). 응답의 시각은 다른 API처럼 오프셋 없는 UTC입니다.

## 화면에서 부르는 순서

1. 물품을 조회합니다(`GET /api/v1/items/{id}`). `availableFrom`이 `null`이면 일반 물품이므로 [즉시 대여](RENTAL.md)를 씁니다. 값이 있으면 아래로 갑니다.
2. `GET /api/v1/rentals/queue?itemId=3`으로 내 접수가 있는지 봅니다. 새로고침한 휴대폰도 여기서 결과를 되찾습니다. 404 `QUEUE_ENTRY_NOT_FOUND`면 아직 신청하지 않은 것입니다.
3. `availableFrom`까지 남은 시간을 보여 주고, 지나면 신청 버튼을 켭니다. 값 뒤에 `Z`를 붙여 UTC로 읽습니다. 휴대폰 시계가 서버보다 빠르면 409 `ITEM_NOT_OPEN_YET`이 올 수 있으니, 버튼을 끄지 말고 다시 누르게 합니다.
4. 버튼을 누르면 `POST /api/v1/rentals/queue`를 보냅니다.
5. `status`가 `WAITING`이면 응답을 받은 뒤 500ms를 기다려 2번을 다시 부릅니다. 이 간격은 화면이 결과를 확인하는 주기입니다. `SUCCEEDED`나 `FAILED`가 나오면 멈춥니다.
6. `SUCCEEDED`면 `rentalId`로 [대여 상세](RENTAL.md)를 열고, `FAILED`면 `resultCode`에 맞는 안내를 보여 줍니다.

```js
const openAt = new Date(item.availableFrom + 'Z')

let entry = (await api.post('/api/v1/rentals/queue', { itemId: item.id, rentalDays: 1 })).data
while (entry.status === 'WAITING') {
  await new Promise((resolve) => setTimeout(resolve, 500))
  entry = (await api.get('/api/v1/rentals/queue', { params: { itemId: item.id } })).data
}
```

화면을 벗어나면 반복을 멈춰야 합니다.

마감된 뒤 늦게 온 요청은 줄을 세우지 않고 409 `ITEM_NOT_AVAILABLE`로 바로 거절합니다. 화면에서는 `FAILED`와 똑같이 「마감」으로 보여 주면 됩니다.

성공한 회원이 다시 누르면 409 `QUEUED_RENTAL_EXISTS`가 옵니다. 응답을 받지 못해 다시 누른 경우일 수 있으므로, 이 코드를 받으면 2번 조회로 내 결과를 확인합니다.

### 회원 화면이 하는 일

물품 상세의 `RentalQueuePanel.vue`(모양)와 `useRentalQueue.js`(상태와 반복 조회)가 위 순서를 맡습니다.

- **휴대폰 시계:** 응답의 `Date` 헤더로 서버 시각을 어림해 남은 시간을 보여 줍니다(`utils/serverClock.js`). 시계가 몇 분 어긋난 휴대폰에서도 1초 안팎으로 맞습니다. 그래도 먼저 눌러 `ITEM_NOT_OPEN_YET`이 오면 버튼을 켜 둔 채 다시 누르게 합니다.
- **연결이 끊겼을 때:** 보이던 상태를 지우지 않고 2초마다 다시 조회합니다. 신청의 응답을 받지 못했으면 내 접수를 조회해, 새 접수가 있으면 이어 가고 없으면 다시 누르게 합니다.
- **반납한 뒤:** 접수는 반납이 끝나도 `SUCCEEDED`로 남습니다. 그래서 성공 화면을 보여 주기 전에 대여 상세의 `returnedAt`을 확인합니다.
- **조회 간격:** 대기 중 0.5초, 신청 전 30초(관리자가 오픈 시각을 바꾸면 따라감). 결과가 나왔거나 화면이 꺼졌거나 다른 화면으로 가면 멈춥니다. 꺼진 화면을 다시 켜면 한 번 확인합니다.

## 접수

```json
{ "itemId": 3, "rentalDays": 1 }
```

입력 조건은 즉시 대여와 같습니다(`rentalDays`는 1~7). 접수와 조회는 같은 형식으로 응답합니다.

```json
{
  "queueId": 120, "itemId": 3, "status": "WAITING", "resultCode": null, "rentalId": null,
  "waitingAhead": 4, "requestedAt": "2026-12-24T01:30:00.123456", "processedAt": null
}
```

| 필드 | 뜻 |
|---|---|
| `queueId` | 접수 번호. 같은 물품에서는 작을수록 먼저 접수 |
| `status` | `WAITING`(처리 대기), `SUCCEEDED`(대여됨), `FAILED`(대여하지 못함) |
| `resultCode` | 처리 결과. 처리 전에는 `null` |
| `rentalId` | 성공했을 때 만들어진 대여 ID |
| `waitingAhead` | 내 앞에 남은 접수 수. 처리가 끝나면 `null` |

이미 기다리는 회원이 다시 누르면 새로 접수하지 않고 기존 접수를 돌려줍니다. 이때 새로 보낸 `rentalDays`는 쓰지 않습니다.

| `resultCode` | 뜻 |
|---|---|
| `RENTAL_CREATED` | 대여 성공 |
| `ITEM_ALREADY_RENTED` | 먼저 접수한 회원이 빌림 |
| `QUEUED_RENTAL_EXISTS` | 그 사이 다른 시각 오픈 물품을 빌림(1인 1개) |
| `OVERDUE_RENTAL_EXISTS` | 연체 중인 대여가 있음 |
| `MEMBER_NOT_RENTABLE` | 이용 정지 등으로 대여할 수 없는 회원 |
| `ITEM_NOT_AVAILABLE` | 접수 뒤 물품이 수리·분실로 바뀜 |
| `MEMBER_WITHDRAWN` | 접수 뒤 탈퇴 |

## 1인 1개

시각 오픈 물품을 대기열로 빌려 아직 반납하지 않은 회원은 다른 시각 오픈 물품을 빌릴 수 없습니다. 관리자가 반납을 확인해야 반납한 것으로 봅니다.

- 여러 물품에 함께 접수하는 것은 됩니다. 그중 하나가 성공하면 나머지는 `QUEUED_RENTAL_EXISTS`로 끝납니다.
- 일반 물품 대여는 세지 않고 막지도 않습니다.

## 오픈 시각 (관리자)

```json
{ "availableFrom": "2026-12-24T10:30:00+09:00" }
```

- **시간대를 반드시 붙입니다.** 한국 시각은 `+09:00`, UTC는 `Z`입니다. 없으면 400입니다. 한국 시각을 UTC로 잘못 읽으면 9시간 늦게 열리기 때문입니다. 화면에서는 `date.toISOString()`을 보내면 됩니다.
- 지난 시각을 넣으면 바로 대기열로 열립니다.
- 응답은 [물품 응답](ITEM.md#물품-응답)이고 `availableFrom`은 UTC로 바뀌어 나옵니다.
- 접수가 한 건이라도 생기면 처리가 끝난 뒤에도 바꾸거나 해제할 수 없습니다(409 `OPEN_TIME_LOCKED`). **리허설에 쓴 물품은 다시 쓸 수 없으니** 발표용 물품은 새로 등록합니다.

관리자 화면에서는 물품 상세의 「시각 오픈」 칸에서 한국 시간으로 지정·변경·해제합니다. 등록한 직후부터 오픈 시각을 저장하기 전까지는 일반 물품이라 회원이 바로 빌릴 수 있습니다. 먼저 빌려 가는 일을 막으려면 이 순서로 합니다.

1. 초기 상태를 「수리 중」으로 골라 물품을 등록합니다.
2. 오픈 시각을 저장합니다.
3. 「수리 완료」를 눌러 「대여 가능」으로 바꿉니다.

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 요청 본문의 필수값 누락, 대여 일수 범위 오류, 시간대 없는 오픈 시각 |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 |
| 403 | `FORBIDDEN`, `MEMBER_NOT_RENTABLE` | 역할 불일치 또는 대여 자격 없음 |
| 404 | `ITEM_NOT_FOUND`, `QUEUE_ENTRY_NOT_FOUND` | 없는 물품, 또는 그 물품에 접수한 적 없음 |
| 409 | `ITEM_NOT_OPEN_YET` | 아직 오픈 전 |
| 409 | `QUEUE_NOT_USED` | 오픈 시각이 없는 일반 물품. 즉시 대여를 써야 함 |
| 409 | `QUEUE_REQUIRED` | 시각 오픈 물품을 즉시 대여로 신청함 |
| 409 | `QUEUED_RENTAL_EXISTS` | 반납하지 않은 시각 오픈 물품이 있음 |
| 409 | `OVERDUE_RENTAL_EXISTS` | 연체 중인 대여가 있음 |
| 409 | `ITEM_NOT_AVAILABLE`, `ACTIVE_RENTAL_EXISTS` | 이미 마감됐거나 대여할 수 없는 상태 |
| 409 | `OPEN_TIME_LOCKED` | 접수가 생긴 물품의 오픈 시각 변경 |

## 서버 설정

작업자 실행 종료 후 다음 확인까지의 대기 시간은 `bilim.rental-queue.poll-delay-ms`(기본 200)입니다. 할 일을 메모리에 두지 않고 매번 DB에서 찾으므로, 서버가 꺼졌다 켜져도 남은 접수를 이어서 처리합니다.

동시에 몰렸을 때의 시험 방법과 결과는 [대기열 동시성 테스트](../test/RENTAL_QUEUE.md)에 있습니다.
