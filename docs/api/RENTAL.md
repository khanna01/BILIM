# 즉시 대여·내 대여·반납 API

활성 회원(`MEMBER`, `ACTIVE`)이 현재 연체가 없을 때 물품 한 개를 대여합니다. 회원 ID는 [액세스 토큰](AUTH.md)에서 확인합니다.
오픈 시각이 있는 물품은 이 API로 빌릴 수 없습니다. [시각 오픈 대기열](RENTAL_QUEUE.md)을 사용합니다.

## 요청

```http
POST /api/v1/rentals
Authorization: Bearer <accessToken>
Content-Type: application/json

{
  "itemId": 3,
  "rentalDays": 2
}
```

| 필수 필드 | 입력 조건 |
|---|---|
| `itemId` | 물품 ID, 양의 정수 |
| `rentalDays` | 대여 일수, 1~7 사이의 정수 |

## 응답

성공하면 **201 Created**와 함께 생성된 대여 ID를 반환합니다. 프론트에서는 이 값을 대여 상세 조회와 반납 요청에 사용합니다.

```json
{ "rentalId": 42 }
```

반납 기한은 서버의 대여 시각에 대여 일수를 더한 시각입니다.

실패하면 다음 형식으로 오류를 반환합니다.

```json
{ "code": "ITEM_NOT_AVAILABLE", "message": "대여 가능한 상태의 물품이 아닙니다." }
```

| HTTP | 주요 오류 코드 | 원인 |
|---|---|---|
| 400 | `INVALID_INPUT` | 필수값 누락 또는 입력 범위 오류 |
| 401 | [인증 오류](AUTH.md) | 토큰 누락·만료 또는 유효하지 않은 세션 |
| 403 | `FORBIDDEN`, `MEMBER_NOT_RENTABLE` | 회원 권한 또는 대여 자격 미충족 |
| 404 | `ITEM_NOT_FOUND` | 존재하지 않는 물품 |
| 409 | `OVERDUE_RENTAL_EXISTS` | 현재 연체 중인 대여가 있음 |
| 409 | `ITEM_NOT_AVAILABLE`, `ACTIVE_RENTAL_EXISTS` | 대여 불가 상태이거나 미종료 대여가 있음 |
| 409 | `QUEUE_REQUIRED` | 시각 오픈 물품이라 대기열로 신청해야 함 |

## 내 대여 목록과 요약 (4.4)

회원 토큰의 본인 기록만 조회합니다. 미인증은 401, 관리자 토큰은 403입니다.
연체 중에도 조회와 반납 신청이 가능합니다. 시각은 오프셋 없는 UTC이며 화면은 한국 시간으로 표시합니다.

### GET /api/v1/rentals?progress=UNRETURNED&page=1&size=10

기본값은 위와 같습니다. progress는 미반납 UNRETURNED 또는 완료 RETURNED입니다.
page는 1 이상, size는 1~100이며 유효하지 않은 조건은 400입니다.
대여 시각과 ID 내림차순으로 정렬합니다. 빈 페이지의 items는 빈 배열입니다.

언어를 지정하려면 `GET /api/v1/rentals?progress=UNRETURNED&page=1&size=10&locale=en`처럼 호출합니다. 다음은 영문 번역이 준비된 경우입니다.

- `itemName`과 `managementCode`는 대여 시점의 물품명과 관리번호입니다.
- `translatedName`은 현재 공개 물품의 요청 언어와 원문 버전이 일치하는 READY 번역명입니다. 언어를 생략하거나 번역이 준비되지 않았거나 분실·폐기 상태이면 `null`입니다. 이때 화면은 대여 당시 이름을 표시합니다.

```json
{
  "items": [{
    "rentalId": 42, "itemId": 3, "itemName": "우산", "translatedName": "Umbrella", "managementCode": "A3",
    "rentedAt": "2026-12-15T03:00:00", "dueAt": "2026-12-17T03:00:00",
    "returnEffectiveAt": null, "returnedAt": null,
    "returnPending": true, "pendingReturnRequestId": 42, "overdue": true, "returnedLate": false, "overdueSeconds": 600
  }],
  "page": 1, "size": 10, "total": 1
}
```

### GET /api/v1/rentals/summary

```json
{ "unreturnedCount": 1, "returnPendingCount": 1, "overdueCount": 1 }
```

탭과 페이지에 관계없이 본인의 전체 미반납 대여에서 계산합니다. 위 예시처럼 10분 늦게 신청한 한 건이 세 항목에 모두 포함될 수 있습니다.
판정 기준과 경계값은 [내 대여 가이드](MY_RENTALS_GUIDE.md)를 참고하세요.

## 반납 신청·확인 및 대여 상세

모든 요청은 `Authorization: Bearer <accessToken>`을 사용합니다. 날짜와 시각은 UTC 기준이며 오프셋 없는 ISO 8601 형식입니다.

| 권한 | 요청 | 성공 |
|---|---|---|
| 회원 | `POST /api/v1/rentals/{rentalId}/return-requests` | 201 |
| 회원 | `PATCH /api/v1/rentals/{rentalId}/return-requests/{requestId}/cancel` | 204 |
| 관리자 | `PATCH /api/v1/admin/return-requests/{requestId}/complete` | 200 |
| 회원 | `GET /api/v1/rentals/{rentalId}` | 200 |
| 관리자 | `GET /api/v1/admin/rentals/{rentalId}` | 200 |

### 회원 반납 신청 취소

내 대여 목록의 `pendingReturnRequestId`를 신청 번호로 사용합니다. 대기 중인 신청이 없으면 값은 null입니다. 요청 본문은 없으며 본인의 대기 중인 신청만 취소할 수 있습니다. 타인의 대여는 403, 이미 처리됐거나 해당 대여의 대기 신청과 번호가 다르면 409를 반환합니다.

취소 시 신청은 `CANCELLED`로 기록됩니다. 대여와 반납 기한을 유지하고 기한이 지났다면 즉시 연체로 표시합니다. 재신청하면 새 신청 번호가 발급됩니다.

### 회원 반납 신청

본인의 미종료 대여 중 물품이 RENTED인 경우에 신청합니다. 정지·연체 중에도 가능합니다.
본문은 생략할 수 있으며 회원 전달 사항은 최대 1,000자입니다.

```json
{"memberMessage":"구성품 포함"}
```

응답 예시

```json
{
  "returnRequestId": 21, "rentalId": 9, "status": "PENDING",
  "requestedAt": "2026-12-18T08:50:00", "itemName": "우산", "managementCode": "A5"
}
```

[대여 중 분실](ITEM.md#수리분실-상태-변경)로 처리하면 대기 신청은 자동으로 `REJECTED`가 됩니다. 별도 일반 반려 API는 없습니다. 물품을 찾아 관리자가 `RENTED`로 복원하면 회원이 새로 신청합니다.

기한 내 유효한 신청은 관리자 확인이 늦어져도 연체에서 제외합니다. 확인 전에는 대여가 유지되며 재대여할 수 없습니다.

### 관리자 반납 완료

실물과 구성품을 회수한 관리자가 신청 ID로 처리합니다. itemStatus는 정상 AVAILABLE 또는 파손 REPAIR입니다.
상태 이력에 기록할 reason은 필수이며 공백을 제외한 문자가 있어야 합니다(최대 1,000자).
adminNote는 선택 사항입니다(최대 10,000자). 두 값 모두 회원에게 공개되지 않습니다.

```json
{"itemStatus":"REPAIR","reason":"손잡이 파손","adminNote":"수리 예정"}
```

응답 예시

```json
{
  "returnRequestId": 21, "rentalId": 9, "status": "COMPLETED", "itemStatus": "REPAIR",
  "returnEffectiveAt": "2026-12-18T08:50:00", "returnedAt": "2026-12-19T01:00:00"
}
```

### 대여 상세

회원은 본인 대여만 조회합니다. 물품명과 관리번호는 대여 당시 값입니다. 상세 응답에는 `translatedName`이 없습니다. 회원 상세 화면은 [물품 상세](ITEM.md)에 `locale`을 보내 현재 번역명을 따로 확인합니다. 물품이 비공개이거나 조회에 실패해도 대여 당시 이름을 표시합니다.
returnHistory는 신청 시각과 ID 오름차순입니다. 완료 전에는 returnEffectiveAt과 returnedAt이 null입니다.
대기 신청의 인정 시각은 해당 PENDING 행의 requestedAt으로 확인합니다.

```json
{
  "rentalId": 9, "itemId": 5, "itemName": "우산", "managementCode": "A5",
  "rentalDays": 2, "rentedAt": "2026-12-16T09:00:00", "dueAt": "2026-12-18T09:00:00",
  "returnEffectiveAt": "2026-12-18T08:50:00", "returnedAt": "2026-12-19T01:00:00",
  "returnPending": false, "overdue": false, "returnedLate": false,
  "returnHistory": [{
    "returnRequestId": 21, "status": "COMPLETED", "memberMessage": "구성품 포함",
    "requestedAt": "2026-12-18T08:50:00", "resolvedAt": "2026-12-19T01:00:00", "publicReason": null
  }]
}
```

관리자는 모든 회원의 개별 대여를 조회할 수 있습니다. 응답의 memberId는 대여자 ID이며 rental은 위 회원 상세 객체입니다.
adminNotes 배열의 각 항목에는 returnRequestId, authorId, body, createdAt이 포함됩니다.

### 반납 관련 오류

| HTTP | 코드 | 원인 |
|---|---|---|
| 400 | INVALID_INPUT | 입력 길이, 회수 상태, 필수 사유 오류 |
| 401 | 인증 오류 | 인증 누락 또는 만료 |
| 403 | FORBIDDEN | 타인 대여 또는 역할 불일치 |
| 404 | RENTAL_NOT_FOUND, RETURN_NOT_FOUND | 대여 또는 신청 없음 |
| 409 | RETURN_PENDING | 이미 대기 중인 반납 신청 존재 |
| 409 | RETURN_CONFLICT | 종료된 대여, 중복 완료, 분실 등 처리 불가 상태 |
