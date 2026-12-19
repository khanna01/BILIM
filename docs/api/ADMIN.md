# 관리자 조회 API

관리자 화면이 쓰는 조회 API입니다. 모든 요청은 ADMIN 권한의 `Authorization: Bearer <accessToken>`이 필요하며, 날짜와 시각은 UTC 기준의 오프셋 없는 ISO 8601 형식입니다. 반납 완료 처리와 대여 상세는 [대여 API](RENTAL.md)를 참고합니다.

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
| `keyword` | 회원명, 대여 당시 물품명, 대여 당시 관리번호 중 하나에 포함된 글자 |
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
    "returnPending": false, "overdue": true
  }],
  "page": 1, "size": 20, "total": 1
}
```

- `returnedAt`이 null이면 미반납입니다.
- `returnPending`은 관리자 확인을 기다리는 반납 신청이 있다는 뜻입니다.
- `overdue`는 [트랜잭션 규칙](../database/TRANSACTIONS.md)의 현재 연체이며 신규 대여 제한과 같은 SQL 조건을 사용합니다. 기한 내 신청은 연체가 아니고, 늦은 신청은 관리자가 완료할 때까지 연체입니다. 이미 완료된 대여는 늦게 반납했어도 `false`입니다.
- `returnPending`과 `overdue`는 동시에 `true`일 수 있습니다.

## 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 페이지 범위, 숫자·구분 값 오류 |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 |
| 403 | `FORBIDDEN` | 관리자가 아닌 회원 |
