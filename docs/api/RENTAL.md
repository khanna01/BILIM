# 즉시 대여 API

활성 회원(`MEMBER`, `ACTIVE`)이 현재 연체가 없을 때 물품 한 개를 대여합니다. 회원 ID는 [액세스 토큰](AUTH.md)에서 확인합니다.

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

성공하면 **201 Created**를 반환합니다. 응답 본문은 없으며, 반납 기한은 서버의 대여 시각에 대여 일수를 더한 시각입니다.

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
