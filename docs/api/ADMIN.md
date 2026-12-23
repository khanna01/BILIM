# 관리자 조회 API

관리자 화면이 쓰는 조회 API입니다. 모든 요청은 ADMIN 권한의 `Authorization: Bearer <accessToken>`이 필요하며, 날짜와 시각은 UTC 기준의 오프셋 없는 ISO 8601 형식입니다. 반납 완료 처리와 대여 상세는 [대여 API](RENTAL.md)를 참고합니다.

실시간 관리 현황과 [연체·반납 임박 집계](../test/RENTAL_ATTENTION.md)는 기준 시각이 다릅니다. ADM-12는 집계 시점의 목록을 보존합니다. ADM-13 일별 통계는 테이블만 있어 이 API로 조회할 수 없습니다.

## 목록 공통 형식 (C17 제안)

목록 요청은 `page`와 `size`를 받습니다. 응답은 아래 한 가지 형식이며, 백엔드에서는 `global/dto`의 `PageQuery`와 `PageResponse`를 사용합니다.

| 요청 값 | 기본값 | 범위 |
|---|---|---|
| `page` | 1 | 1 이상. 첫 페이지가 1 |
| `size` | 20 | 1~100 |

```json
{ "items": [], "page": 1, "size": 20, "total": 57 }
```

- `total`은 검색 조건에 맞는 전체 건수이며 모든 페이지에서 같습니다.
- 마지막 페이지를 넘으면 `items`는 빈 배열이고 `total`은 그대로입니다.
- 범위를 벗어나거나 숫자가 아닌 값은 400 `INVALID_INPUT`입니다.

## 전체 대여 목록

```http
GET /api/v1/admin/rentals?keyword=우산&progress=UNRETURNED&page=1&size=20
```

| 요청 값 (모두 선택) | 설명 |
|---|---|
| `keyword` | 대여번호와 일치하거나 회원명, 대여 당시 물품명, 대여 당시 관리번호 중 하나에 포함된 글자 |
| `progress` | `UNRETURNED` 미반납, `RETURNED` 반납 완료. 생략하면 전체 |
| `itemId` | 해당 물품의 대여만 조회 (물품 상세의 현재·과거 대여) |
| `memberId` | 해당 회원의 대여만 조회 (회원 상세의 대여 이력) |

여러 조건을 함께 보내면 모두 만족하는 대여만 나옵니다. 최근 대여가 먼저 나옵니다.

```json
{
  "items": [{
    "rentalId": 9, "memberId": 7, "memberName": "김회원",
    "itemId": 5, "itemName": "우산", "managementCode": "A5",
    "rentedAt": "2026-12-17T01:00:00", "dueAt": "2026-12-18T01:00:00", "returnedAt": null,
    "returnPending": false, "overdue": true, "returnedLate": false
  }],
  "page": 1, "size": 20, "total": 1
}
```

- `returnedAt`이 null이면 미반납입니다.
- `returnPending`은 관리자 확인을 기다리는 반납 신청이 있다는 뜻입니다.
- `overdue`는 [트랜잭션 규칙](../database/TRANSACTIONS.md)의 현재 연체이며 신규 대여 제한과 같은 SQL 조건을 사용합니다. 기한 내 신청은 연체가 아니고, 늦은 신청은 관리자가 완료할 때까지 연체입니다. 이미 완료된 대여는 늦게 반납했어도 `false`입니다.
- `returnedLate`는 완료된 대여의 과거 지연 반납입니다. 관리자 완료 시각이 아니라 반납 신청 시각이 기한보다 늦었는지로 판단합니다.
- `returnPending`과 `overdue`는 동시에 `true`일 수 있습니다.

## 관리 현황

```http
GET /api/v1/admin/dashboard
```

```json
{
  "returnPendingCount": 3, "overdueRentalCount": 4, "overdueMemberCount": 2, "overduePendingCount": 1,
  "itemCounts": { "AVAILABLE": 12, "RENTED": 6, "REPAIR": 1, "LOST": 1, "DISPOSED": 0 }
}
```

| 값 | 뜻 | 같은 숫자가 나오는 목록 (`total`) |
|---|---|---|
| `returnPendingCount` | 관리자 확인을 기다리는 반납 신청 | `/admin/return-requests?status=PENDING` |
| `overdueRentalCount` | 현재 연체 중인 대여 | `/admin/overdue-rentals` |
| `overdueMemberCount` | 연체 중인 회원 (중복 제거) | `/admin/overdue-members` |
| `overduePendingCount` | 연체이면서 반납 신청이 대기 중인 대여 | `/admin/overdue-rentals`에서 `returnPending`이 `true`인 행 |
| `itemCounts` | 물품 상태별 수. 물품이 없는 상태도 0으로 표시 | `/admin/items?status=` |

- 현황과 목록은 같은 건수 쿼리를 사용합니다. 다만 요청마다 서버 시각으로 다시 계산하므로, 두 요청 사이에 기한이 지나거나 신청이 처리되면 숫자가 달라질 수 있습니다.
- 반납 대기와 연체는 겹칠 수 있으므로 더해서 표시하지 않습니다.

## 반납 신청 목록

```http
GET /api/v1/admin/return-requests?status=PENDING&page=1&size=20
```

`status`는 `PENDING`(기본값), `COMPLETED`, `REJECTED`, `CANCELLED`입니다. 대기는 오래 기다린 신청부터, 나머지는 최근 처리한 신청부터 나옵니다.

```json
{
  "items": [{
    "returnRequestId": 21, "rentalId": 9, "memberId": 7, "memberName": "김회원",
    "itemId": 5, "itemName": "우산", "managementCode": "A5",
    "status": "PENDING", "memberMessage": "구성품 포함",
    "dueAt": "2026-12-18T01:00:00", "requestedAt": "2026-12-17T08:50:00", "resolvedAt": null
  }],
  "page": 1, "size": 20, "total": 1
}
```

## 연체 목록

```http
GET /api/v1/admin/overdue-rentals?page=1&size=20
GET /api/v1/admin/overdue-members?page=1&size=20
```

연체 대여는 기한이 오래 지난 것부터 나옵니다. 각 행은 `rentalId`, `memberId`, `memberName`, `itemId`, `itemName`, `managementCode`, `rentedAt`, `dueAt`, `returnPending`, `overdueMinutes`입니다.

- `overdueMinutes`는 초과 시간(분)이며 1분 미만은 버립니다. 반납 신청이 대기 중이면 신청 시각에서 멈추고, 없으면 조회 시각까지 계산합니다.
- 기한 내에 신청했다면 관리자 확인이 늦어져도 연체가 아닙니다. 화면 시안 S15의 「관리자 반납 완료 시점까지 연체를 계산」 문구는 확정 전 제안이며, 이 API는 [트랜잭션 규칙](../database/TRANSACTIONS.md)을 따릅니다.

연체 회원의 각 행은 다음과 같고, 가장 오래된 기한이 빠른 회원부터 나옵니다.

```json
{ "memberId": 7, "memberName": "김회원", "email": "member@example.com", "overdueCount": 2, "earliestDueAt": "2026-12-15T01:00:00" }
```

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 페이지 범위, 숫자·구분 값 오류 |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 |
| 403 | `FORBIDDEN` | 관리자가 아닌 회원 |

## 연체·반납 임박 집계 (ADM-12)

두 API는 Spring Batch의 `rentalAttentionJob` 성공 이력에서 가장 최근 기준시각을 선택한다.
같은 기준시각에 여러 번 성공하면 마지막 성공 실행의 임박 기간을 사용한다.
[Batch 메타데이터 테이블](../database/README.md#spring-batch-메타데이터-준비-adm-12)이 설치되어 있어야 한다.
응답은 당시 집계 결과이므로 현재 대여 제한에는 사용하지 않는다.

### GET /api/v1/admin/rental-attention/summary

```json
{
  "snapshotAt": "2026-12-20T00:00:00",
  "dueSoonHours": 24,
  "overdueCount": 2,
  "dueSoonCount": 1
}
```

- 최초 성공 전에는 snapshotAt과 dueSoonHours가 null이고 두 건수는 0이다.
- 성공한 집계가 0건이면 기준시각과 당시 임박 기간은 유지되고 두 건수만 0이다.
- 화면에서는 snapshotAt을 한국 시간으로 표시한다. 예시 시각은 한국 시간 12월 20일 오전 9시다.

### GET /api/v1/admin/rental-attention?type=DUE_SOON&page=1&size=20

type을 생략하면 두 유형 모두 조회한다. OVERDUE는 연체, DUE_SOON은 반납 임박이다.
다른 값은 400 INVALID_INPUT이다. 공통 페이지 범위를 적용하고 기한, 대여 ID 오름차순으로 정렬한다.
목록도 기준시각을 포함한다. 요약과 목록 사이에 새 회차가 완료돼 기준시각이 달라지면 둘을 다시 조회한다.

```json
{
  "snapshotAt": "2026-12-20T00:00:00",
  "items": [
    {
      "rentalId": 42, "memberId": 7, "memberName": "김하나",
      "itemId": 3, "itemName": "우산", "managementCode": "A3",
      "attentionType": "DUE_SOON", "dueAt": "2026-12-20T06:00:00",
      "evaluatedAt": "2026-12-20T00:00:00"
    }
  ],
  "page": 1, "size": 20, "total": 1
}
```

total은 유형 필터를 적용한 전체 건수다. 성공 이력이 없으면 snapshotAt은 null이고 items는 빈 배열이다.
판정 유형·기한·판정 시각은 스냅샷 값이며, 회원명·물품명·관리번호는 현재 값이다.
집계 이후 반납한 대여도 해당 회차에 남는다. 상세 화면에서는 `GET /api/v1/admin/rentals/{rentalId}`로 최신 상태를 조회한다.
